package com.alchera.indoor_fire.config.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import com.sun.net.httpserver.HttpServer;

/**
 * FSIF-1451 — 추론 서버 지연 주입(fault injection) 시 read 타임아웃으로 워커 스레드가
 * 응답 지연 시간이 아니라 타임아웃 시점에 회수되는지 검증한다.
 *
 * <p>실제 운영값(read 30s)으로 돌리면 테스트가 30초 걸리므로, 동일한 팩토리 빌더를
 * 짧은 타임아웃으로 재현해 '지연 &gt; 타임아웃'일 때 스레드가 타임아웃 내에 풀리는 메커니즘을 확인한다.
 */
class RestTemplateConfigTest {

  @Test
  @DisplayName("추론 RestTemplate 은 HttpComponents(client5) 풀 팩토리를 사용한다")
  void usesHttpComponentsPooledFactory() {
    RestTemplate restTemplate = RestTemplateConfig.buildPooledRestTemplate(5000, 30000, 100, 50);
    assertThat(restTemplate.getRequestFactory())
        .isInstanceOf(HttpComponentsClientHttpRequestFactory.class);
  }

  @Test
  @DisplayName("연결 불가 호스트에 대해 connect 타임아웃 내에 스레드가 회수된다")
  void connectTimeoutAppliesOnUnreachableHost() {
    // RFC 5737 TEST-NET-1(192.0.2.0/24) — 라우팅되지 않는 예약 대역이라 SYN 응답이 없다.
    // connect 타임아웃이 실제로 적용되면 OS 기본 연결 대기(수십 초)가 아니라
    // 설정값(1s) 근처에서 ResourceAccessException 으로 끊긴다.
    // (deprecated RequestConfig.setConnectTimeout 대신 ConnectionConfig 로 적용됨을 회귀 고정)
    int connectTimeoutMs = 1_000;
    RestTemplate restTemplate =
        RestTemplateConfig.buildPooledRestTemplate(connectTimeoutMs, 30_000, 100, 50);

    long start = System.nanoTime();
    assertThatThrownBy(
            () -> restTemplate.getForEntity("http://192.0.2.1:81/api/inference", String.class))
        .isInstanceOf(ResourceAccessException.class);
    long elapsedMs = (System.nanoTime() - start) / 1_000_000;

    // connect 타임아웃 미적용이면 OS 기본값(수십 초)까지 매달린다. 여유 4s 로 분리.
    assertThat(elapsedMs)
        .as("connect 타임아웃(%dms)이 적용돼 OS 기본 대기 없이 끊겨야 한다", connectTimeoutMs)
        .isLessThan(connectTimeoutMs + 4_000L);
  }

  @Test
  @DisplayName("추론 서버 지연 주입 시 스레드가 read 타임아웃 내에 회수된다")
  void threadsRecoverWithinReadTimeoutOnDelay() throws Exception {
    // 응답 헤더를 보내기 전 서버가 오래 지연 → 정상 응답이 오지 않는 상황을 모사.
    long serverDelayMs = 10_000;
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/api/inference",
        exchange -> {
          try {
            Thread.sleep(serverDelayMs);
            byte[] body = "{}".getBytes();
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
              os.write(body);
            }
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          } catch (IOException ignored) {
            // 클라이언트가 타임아웃으로 끊은 뒤 발생 — 무시
          } finally {
            exchange.close();
          }
        });
    server.setExecutor(Executors.newCachedThreadPool());
    server.start();
    int port = server.getAddress().getPort();
    String url = "http://127.0.0.1:" + port + "/api/inference";

    int readTimeoutMs = 1_000;
    RestTemplate restTemplate = RestTemplateConfig.buildPooledRestTemplate(500, readTimeoutMs, 100, 50);

    int concurrency = 20;
    ExecutorService pool = Executors.newFixedThreadPool(concurrency);
    CountDownLatch done = new CountDownLatch(concurrency);
    AtomicInteger timedOut = new AtomicInteger();
    long start = System.nanoTime();
    try {
      for (int i = 0; i < concurrency; i++) {
        pool.submit(
            () -> {
              try {
                restTemplate.getForEntity(url, String.class);
              } catch (ResourceAccessException e) {
                // read 타임아웃 → 스레드가 즉시 풀림
                timedOut.incrementAndGet();
              } catch (Exception ignored) {
                // 다른 예외도 스레드 회수 자체는 이뤄짐
              } finally {
                done.countDown();
              }
            });
      }
      boolean finished = done.await(serverDelayMs, TimeUnit.MILLISECONDS);
      long elapsedMs = (System.nanoTime() - start) / 1_000_000;

      assertThat(finished).as("모든 호출이 서버 지연(%dms) 전에 끝나야 한다", serverDelayMs).isTrue();
      assertThat(timedOut.get()).as("모든 호출이 read 타임아웃으로 회수").isEqualTo(concurrency);
      // 서버 지연(10s)이 아니라 타임아웃(1s) 기준으로 회수됐음을 확인 (여유 3s).
      assertThat(elapsedMs).isLessThan(readTimeoutMs + 3_000L);
    } finally {
      pool.shutdownNow();
      server.stop(0);
    }
  }
}
