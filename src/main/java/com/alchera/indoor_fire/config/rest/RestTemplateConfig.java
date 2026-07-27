package com.alchera.indoor_fire.config.rest;

import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.core5.util.Timeout;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * RestTemplate 빈 정의.
 *
 * <p>{@code restTemplate} 는 기존 소비자(Slack·주간 리포트·모니터링 등)가 쓰는 기본 빈으로,
 * 타임아웃/풀 정책 없이 유지한다. 추론 서버 호출은 외부 지연에 취약해 Tomcat 워커 스레드가
 * 고갈될 수 있으므로, 명시적 타임아웃·커넥션 풀을 적용한 전용 빈
 * {@code inferenceRestTemplate} 를 분리한다(FSIF-1451).
 *
 * <p>기존 공용 빈을 우회해 자체 {@code new RestTemplate()} 를 쓰는 나머지 호출부는
 * 이번 범위에서 제외하고 별도 티켓으로 관리한다.
 */
@Configuration
public class RestTemplateConfig {

  // connect: 소켓 연결 수립 제한 / read(response): 응답 수신 제한 / pool: 동시 커넥션 상한.
  // 기본값은 코드에 두되 application.properties·환경변수(INFERENCE_REST_*)로 오버라이드 가능.
  @Value("${inference.rest.connect-timeout-ms:5000}")
  private int inferenceConnectTimeoutMs;

  @Value("${inference.rest.read-timeout-ms:30000}")
  private int inferenceReadTimeoutMs;

  @Value("${inference.rest.pool.max-total:100}")
  private int inferencePoolMaxTotal;

  @Value("${inference.rest.pool.max-per-route:50}")
  private int inferencePoolMaxPerRoute;

  // [FSIF-1483] Slack webhook 발송 전용 타임아웃/풀. 공용 restTemplate(무제한) 대신
  // slackRestTemplate 을 SlackService 에 주입해 Slack POST hang 으로 인한 알림 유실을 막는다.
  @Value("${slack.rest.connect-timeout-ms:3000}")
  private int slackConnectTimeoutMs;

  @Value("${slack.rest.read-timeout-ms:5000}")
  private int slackReadTimeoutMs;

  @Value("${slack.rest.pool.max-total:20}")
  private int slackPoolMaxTotal;

  @Value("${slack.rest.pool.max-per-route:20}")
  private int slackPoolMaxPerRoute;

  @Bean
  @Primary
  public RestTemplate restTemplate() {
    return new RestTemplate();
  }

  @Bean("inferenceRestTemplate")
  public RestTemplate inferenceRestTemplate() {
    return buildPooledRestTemplate(
        inferenceConnectTimeoutMs, inferenceReadTimeoutMs, inferencePoolMaxTotal, inferencePoolMaxPerRoute);
  }

  /**
   * Slack webhook 발송 전용 RestTemplate(FSIF-1483). 짧은 connect/read 타임아웃으로 Slack POST
   * 무한 hang 을 막아, 이벤트는 커밋됐는데 webhook 만 유실되는 경로를 차단한다.
   */
  @Bean("slackRestTemplate")
  public RestTemplate slackRestTemplate() {
    return buildPooledRestTemplate(
        slackConnectTimeoutMs, slackReadTimeoutMs, slackPoolMaxTotal, slackPoolMaxPerRoute);
  }

  /**
   * Apache HttpComponents(client5) 기반 커넥션 풀·타임아웃을 적용한 RestTemplate 을 만든다.
   * 값을 인자로 받아, 테스트에서 짧은 타임아웃으로 동일한 팩토리를 재현할 수 있게 한다.
   */
  static RestTemplate buildPooledRestTemplate(
      int connectTimeoutMs, int readTimeoutMs, int poolMaxTotal, int poolMaxPerRoute) {
    PoolingHttpClientConnectionManager connectionManager = new PoolingHttpClientConnectionManager();
    connectionManager.setMaxTotal(poolMaxTotal);
    connectionManager.setDefaultMaxPerRoute(poolMaxPerRoute);
    // httpclient5 5.2 부터 connect/socket 타임아웃의 canonical 위치는 ConnectionConfig 다.
    // RequestConfig.setConnectTimeout 은 deprecated 라 버전에 따라 무시될 수 있어,
    // connect(연결 수립)·socket(read) 타임아웃을 연결 매니저의 기본 ConnectionConfig 로 적용한다.
    connectionManager.setDefaultConnectionConfig(
        ConnectionConfig.custom()
            .setConnectTimeout(Timeout.ofMilliseconds(connectTimeoutMs))
            .setSocketTimeout(Timeout.ofMilliseconds(readTimeoutMs))
            .build());

    RequestConfig requestConfig =
        RequestConfig.custom()
            // 풀에서 커넥션을 얻는 대기도 connect 로 함께 제한해, 풀 포화 시 무한 대기를 막는다.
            .setConnectionRequestTimeout(Timeout.ofMilliseconds(connectTimeoutMs))
            // 요청 단위 응답 대기도 read 로 제한(ConnectionConfig 의 socket 타임아웃과 정합).
            .setResponseTimeout(Timeout.ofMilliseconds(readTimeoutMs))
            .build();

    CloseableHttpClient httpClient =
        HttpClients.custom()
            .setConnectionManager(connectionManager)
            .setDefaultRequestConfig(requestConfig)
            .build();

    return new RestTemplate(new HttpComponentsClientHttpRequestFactory(httpClient));
  }
}
