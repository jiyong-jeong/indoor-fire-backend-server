package com.alchera.indoor_fire.service.report;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.dto.report.PrometheusTargetDto;
import com.alchera.indoor_fire.dto.report.PrometheusTargetListResponseDto;
import com.alchera.indoor_fire.dto.report.PrometheusTargetListResponseDto.Summary;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Prometheus 에 등록된 모든 active target 을 DB 매핑 여부와 무관하게 조회한다.
 *
 * - PrometheusClient.getAllTargets() 로 /api/v1/targets 호출
 * - DB 의 Device.prometheusJob 과 매칭되면 client/device 정보 enrich, 아니면 orphan
 * - health, linked 필터 지원
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PrometheusTargetService {

  private final PrometheusClient prometheusClient;
  private final DeviceRepository deviceRepository;

  public PrometheusTargetListResponseDto query(String healthFilter, Boolean linkedFilter) {
    List<Map<String, Object>> rawTargets = prometheusClient.getAllTargets();
    Map<String, Device> jobToDevice = buildJobIndex();

    List<PrometheusTargetDto> items = new ArrayList<>(rawTargets.size());
    for (Map<String, Object> raw : rawTargets) {
      PrometheusTargetDto dto = toDto(raw, jobToDevice);
      if (dto == null) continue;
      items.add(dto);
    }

    if (healthFilter != null && !healthFilter.isBlank()) {
      String filter = healthFilter.trim().toLowerCase();
      items = items.stream()
          .filter(item -> filter.equals(item.getHealth()))
          .toList();
    }

    if (linkedFilter != null) {
      boolean wantLinked = linkedFilter;
      items = items.stream()
          .filter(item -> item.isLinked() == wantLinked)
          .toList();
    }

    return PrometheusTargetListResponseDto.builder()
        .summary(summarize(items))
        .items(items)
        .build();
  }

  private Map<String, Device> buildJobIndex() {
    Map<String, Device> map = new HashMap<>();
    for (Device device : deviceRepository.findByIsActiveTrueAndIsDeletedFalse()) {
      if (!device.hasPrometheusJob()) continue;
      map.putIfAbsent(device.getPrometheusJob(), device);
    }
    return map;
  }

  @SuppressWarnings("unchecked")
  private PrometheusTargetDto toDto(Map<String, Object> raw, Map<String, Device> jobToDevice) {
    if (raw == null) return null;

    Map<String, Object> labels = (Map<String, Object>) raw.get("labels");
    String job = labels != null ? Objects.toString(labels.get("job"), null) : null;
    String instance = labels != null ? Objects.toString(labels.get("instance"), null) : null;

    PrometheusTargetDto.PrometheusTargetDtoBuilder builder = PrometheusTargetDto.builder()
        .job(job)
        .instance(instance)
        .health(Objects.toString(raw.get("health"), null))
        .scrapeUrl(Objects.toString(raw.get("scrapeUrl"), null))
        .scrapePool(Objects.toString(raw.get("scrapePool"), null))
        .lastScrape(Objects.toString(raw.get("lastScrape"), null))
        .lastScrapeDurationSec(toDouble(raw.get("lastScrapeDuration")))
        .lastError(Objects.toString(raw.get("lastError"), null));

    if (job != null) {
      Device device = jobToDevice.get(job);
      if (device != null) {
        Client client = device.getClient();
        builder
            .linkedDeviceId(device.getId())
            .linkedDeviceName(device.getName())
            .linkedClientId(client != null ? client.getId() : null)
            .linkedClientName(client != null ? client.getName() : null);
      }

      // 직전 7일 평균 CPU/Mem/Storage + 등급 — DeviceResourceStatus 와 동일 계산
      Double cpu = prometheusClient.getWeeklyAvgCpu(job);
      Double mem = prometheusClient.getWeeklyAvgMem(job);
      Double storage = prometheusClient.getWeeklyAvgStorage(job);
      builder
          .cpu(cpu)
          .mem(mem)
          .memUsage(prometheusClient.getMemUsageGiB(job))
          .memTotal(prometheusClient.getMemTotalGiB(job))
          .storage(storage)
          .storageTotal(prometheusClient.getStorageTotalGiB(job))
          .status(ReportStatusCalculator.resolveHwStatus(cpu, mem, storage));
    }

    return builder.build();
  }

  private Double toDouble(Object value) {
    if (value == null) return null;
    if (value instanceof Number n) return n.doubleValue();
    try {
      return Double.parseDouble(value.toString());
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private Summary summarize(List<PrometheusTargetDto> items) {
    int up = 0;
    int down = 0;
    int unknown = 0;
    int linked = 0;
    int orphan = 0;
    int normal = 0;
    int caution = 0;
    int warning = 0;
    for (PrometheusTargetDto item : items) {
      String health = item.getHealth();
      if ("up".equalsIgnoreCase(health)) up++;
      else if ("down".equalsIgnoreCase(health)) down++;
      else unknown++;

      if (item.isLinked()) linked++;
      else orphan++;

      switch (Objects.toString(item.getStatus(), "")) {
        case "warning" -> warning++;
        case "caution" -> caution++;
        case "normal"  -> normal++;
        default        -> { /* status 미계산 (job 없음 등) — 카운트 제외 */ }
      }
    }
    return Summary.builder()
        .totalTargets(items.size())
        .upCount(up)
        .downCount(down)
        .unknownCount(unknown)
        .linkedCount(linked)
        .orphanCount(orphan)
        .normalCount(normal)
        .cautionCount(caution)
        .warningCount(warning)
        .build();
  }
}
