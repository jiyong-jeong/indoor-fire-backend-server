package com.alchera.indoor_fire.service.report;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class PrometheusClient {

    @Value("${grafana.url}")
    private String grafanaUrl;

    @Value("${grafana.datasource.id:1}")
    private int datasourceId;

    @Value("${grafana.username}")
    private String username;

    @Value("${grafana.password}")
    private String password;

    private final RestTemplate restTemplate = new RestTemplate();

    public Double getWeeklyAvgCpu(String prometheusJob) {
        return clampPercent("cpu", prometheusJob, querySingleValue(weeklyAvgCpuQuery(prometheusJob)));
    }

    /**
     * 주간 평균 CPU 사용률(%) PromQL.
     *
     * FSIF-1491: 기존 쿼리는 {@code 100 - avg(avg_over_time(irate(...idle...)[7d:5m])) * 100} 이었고
     * 두 가지 이유로 음수가 나왔다.
     * <ul>
     *   <li>{@code irate} 는 마지막 두 샘플만 쓰므로 호스트 재부팅(누적 카운터 리셋) 시 이전값을 0으로 간주해
     *       (부팅후 idle초 / 스크랩간격) 이라는 수십 배 스파이크를 반환한다. 이 스파이크가 7일 평균에 섞여
     *       idle 비율이 1 을 크게 넘고, {@code 100 - (…*100)} 이 -3900% 같은 값이 된다.</li>
     *   <li>스크랩 지터/클럭 스큐로 {@code irate} 가 1.02 처럼 살짝 1 을 넘으면 -2% 수준의 작은 음수가 나온다.</li>
     * </ul>
     * 대응: (1) {@code rate} 로 바꿔 구간 전체를 평균내고 카운터 리셋을 보정하게 하고,
     * (2) {@code 100 -} 반전을 subquery 안으로 옮겨 매 5분 샘플을 "사용률 %" 로 만든 뒤 7일 평균을 낸다.
     * 바깥에서 반전하면 평균이 먼저 오염되므로 스파이크 한 번이 주간 값 전체를 끌어내린다.
     *
     * 상한/하한 방어는 Prometheus 버전 의존({@code clamp} 는 2.33+)을 피하려고 Java 쪽
     * {@link #clampPercent}에서 처리한다.
     */
    static String weeklyAvgCpuQuery(String prometheusJob) {
        return String.format(
            "avg_over_time((100 - avg(rate(node_cpu_seconds_total{job=\"%s\",mode=\"idle\"}[5m])) * 100)[7d:5m])",
            prometheusJob);
    }

    /**
     * 백분율 지표를 0~100 으로 잘라낸다. 범위를 벗어난 값은 재발 추적을 위해 WARN 으로 남긴다(FSIF-1491).
     * null(조회 실패/무결과)은 그대로 통과시켜 상위의 fail-open 처리를 유지한다.
     */
    static Double clampPercent(String metric, String prometheusJob, Double value) {
        if (value == null) return null;
        if (!Double.isFinite(value)) {
            log.warn("Prometheus {} usage not finite for job [{}]: {} — treated as no value",
                metric, prometheusJob, value);
            return null;
        }
        if (value < 0.0 || value > 100.0) {
            log.warn("Prometheus {} usage out of range for job [{}]: {}% — clamped to 0~100",
                metric, prometheusJob, value);
            return value < 0.0 ? 0.0 : 100.0;
        }
        return value;
    }

    public Double getWeeklyAvgMem(String prometheusJob) {
        String query = String.format(
            "avg_over_time((1 - node_memory_MemAvailable_bytes{job=\"%s\"} / node_memory_MemTotal_bytes{job=\"%s\"})[7d:5m]) * 100",
            prometheusJob, prometheusJob);
        return querySingleValue(query);
    }

    public String getMemUsageGiB(String prometheusJob) {
        String query = String.format(
            "node_memory_MemTotal_bytes{job=\"%s\"} - node_memory_MemAvailable_bytes{job=\"%s\"}",
            prometheusJob, prometheusJob);
        Double bytes = querySingleValue(query);
        return bytes != null ? String.format("%.2f GiB", bytes / (1024.0 * 1024.0 * 1024.0)) : null;
    }

    public String getMemTotalGiB(String prometheusJob) {
        String query = String.format("node_memory_MemTotal_bytes{job=\"%s\"}", prometheusJob);
        Double bytes = querySingleValue(query);
        return bytes != null ? String.format("%.2f GiB", bytes / (1024.0 * 1024.0 * 1024.0)) : null;
    }

    public Double getWeeklyAvgStorage(String prometheusJob) {
        String query = String.format(
            "avg_over_time(((node_filesystem_size_bytes{job=\"%s\",mountpoint=\"/\",fstype!=\"tmpfs\"} - node_filesystem_free_bytes{job=\"%s\",mountpoint=\"/\",fstype!=\"tmpfs\"}) / node_filesystem_size_bytes{job=\"%s\",mountpoint=\"/\",fstype!=\"tmpfs\"})[7d:5m]) * 100",
            prometheusJob, prometheusJob, prometheusJob);
        return querySingleValue(query);
    }

    public String getStorageTotalGiB(String prometheusJob) {
        String query = String.format(
            "node_filesystem_size_bytes{job=\"%s\",mountpoint=\"/\",fstype!=\"tmpfs\"}",
            prometheusJob);
        Double bytes = querySingleValue(query);
        return bytes != null ? String.format("%.2f GiB", bytes / (1024.0 * 1024.0 * 1024.0)) : null;
    }

    /**
     * Prometheus 의 모든 active target 을 그대로 반환한다.
     * 결과 원소는 /api/v1/targets 응답의 activeTargets 배열 요소를 디코딩한 Map 이며,
     * 호출 측이 labels.job / health / lastScrape / lastError 등을 사용한다.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllTargets() {
        try {
            URI uri = UriComponentsBuilder
                .fromHttpUrl(grafanaUrl + "/api/datasources/proxy/" + datasourceId + "/api/v1/targets")
                .queryParam("state", "active")
                .build()
                .encode()
                .toUri();

            ResponseEntity<Map> response = restTemplate.exchange(uri, HttpMethod.GET,
                new HttpEntity<>(basicAuthHeaders()), Map.class);

            if (response.getBody() == null) return Collections.emptyList();

            Map<String, Object> data = (Map<String, Object>) response.getBody().get("data");
            if (data == null) return Collections.emptyList();

            List<Map<String, Object>> active = (List<Map<String, Object>>) data.get("activeTargets");
            return active != null ? active : new ArrayList<>();

        } catch (Exception e) {
            log.warn("Prometheus targets fetch failed: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * Prometheus target health 스냅샷 — 현재 정상 수집 중(health="up")인 job 집합과 조회 성공 여부.
     *
     * FSIF-1464: 주간 리포트 '데이터 미수집' 판정의 실시간 신호(담당자 답변 (b))로 쓴다.
     * reachable=false(= active target 이 하나도 없음/조회 실패)인 경우 판정 자체를 보류해야 하므로 별도로 전달한다.
     *
     * 주의: {@code /api/v1/targets?state=active} 는 health=down 인 target 도 activeTargets 에 포함해 반환하므로
     * reachable(=조회 성공) 만으로는 "Prometheus 는 살아있으나 전 타깃이 down" 인 지속형 스크레이프 장애를 걸러내지 못한다.
     * 이 경우 healthyJobs 가 비어 모든 device 가 down 으로 오판될 수 있으므로, 판정 신뢰 여부는 {@link #hasHealthySignal()}
     * (조회 성공 AND up 인 job 이 하나 이상)로 판단한다. 신호가 없으면 판정을 보류(fail-open)한다.
     */
    public record TargetHealth(boolean reachable, Set<String> healthyJobs) {
        /**
         * 미수집 판정을 신뢰할 수 있는 상태인지 여부. 조회에 성공했고(up/down 무관 target 이 있고) up 인 job 이
         * 하나라도 있으면 true. 조회 실패거나 up 인 job 이 하나도 없으면(전체 스크레이프 장애로 추정) false 로,
         * 이 경우 호출 측은 판정을 보류해 리포트가 통째로 미발송되는 것을 막는다.
         */
        public boolean hasHealthySignal() {
            return reachable && healthyJobs != null && !healthyJobs.isEmpty();
        }
    }

    public TargetHealth getTargetHealth() {
        return toTargetHealth(getAllTargets());
    }

    /**
     * /api/v1/targets 의 activeTargets 배열을 target health 스냅샷으로 변환한다.
     * activeTargets 에는 health=down 인 target 도 섞여 오므로, healthyJobs 에는 health="up" 인 job 만 담는다.
     * (HTTP 호출과 분리해 파싱·필터링을 단위 테스트로 검증하기 위해 package-private 로 분리 — FSIF-1464 리뷰 반영)
     */
    static TargetHealth toTargetHealth(List<Map<String, Object>> targets) {
        Set<String> healthy = new HashSet<>();
        if (targets == null) {
            return new TargetHealth(false, healthy);
        }
        for (Map<String, Object> target : targets) {
            if (target == null) continue;
            Object labels = target.get("labels");
            String job = (labels instanceof Map<?, ?> labelMap)
                ? Objects.toString(labelMap.get("job"), null)
                : null;
            if (job == null || job.isBlank()) continue;
            if ("up".equalsIgnoreCase(Objects.toString(target.get("health"), ""))) {
                healthy.add(job);
            }
        }
        return new TargetHealth(!targets.isEmpty(), healthy);
    }

    /**
     * 임의의 PromQL instant query 를 실행해 스칼라(첫 시리즈 value) 하나를 반환한다.
     * 결과가 없거나 조회 실패 시 null(fail-open). 여러 시리즈가 나올 수 있는 쿼리는
     * 호출 측에서 max()/sum() 등으로 단일 값으로 집계해 넘긴다(FSIF-1456 장애 탐지 알람).
     */
    public Double query(String promQL) {
        return querySingleValue(promQL);
    }

    @SuppressWarnings("unchecked")
    private Double querySingleValue(String query) {
        try {
            URI uri = UriComponentsBuilder
                .fromHttpUrl(grafanaUrl + "/api/datasources/proxy/" + datasourceId + "/api/v1/query")
                .queryParam("query", query)
                .queryParam("time", String.valueOf(System.currentTimeMillis() / 1000))
                .build()
                .encode()
                .toUri();

            ResponseEntity<Map> response = restTemplate.exchange(uri, HttpMethod.GET,
                new HttpEntity<>(basicAuthHeaders()), Map.class);

            if (response.getBody() == null) return null;

            Map<String, Object> data = (Map<String, Object>) response.getBody().get("data");
            List<Map<String, Object>> result = (List<Map<String, Object>>) data.get("result");

            if (result == null || result.isEmpty()) return null;

            List<Object> value = (List<Object>) result.get(0).get("value");
            double parsed = Double.parseDouble((String) value.get(1));
            // Prometheus 는 NaN/Inf 를 문자열로 돌려준다. Math.round(NaN) 은 0 이라 그냥 두면
            // "값 없음"이 "0%(정상)"으로 둔갑한다(FSIF-1491). 조회 실패와 동일하게 null 로 넘긴다.
            if (!Double.isFinite(parsed)) {
                log.warn("Prometheus returned non-finite value for query [{}]: {}", query, parsed);
                return null;
            }
            return Math.round(parsed * 100.0) / 100.0;

        } catch (Exception e) {
            log.warn("Prometheus query failed for query [{}]: {}", query, e.getMessage());
            return null;
        }
    }

    private HttpHeaders basicAuthHeaders() {
        String credentials = username + ":" + password;
        String encoded = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Basic " + encoded);
        return headers;
    }
}
