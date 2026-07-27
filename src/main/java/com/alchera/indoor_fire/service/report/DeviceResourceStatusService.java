package com.alchera.indoor_fire.service.report;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.dto.report.DeviceResourceStatusDto;
import com.alchera.indoor_fire.dto.report.DeviceResourceStatusListResponseDto;
import com.alchera.indoor_fire.dto.report.DeviceResourceStatusListResponseDto.Summary;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 모든 활성 client 의 device 리소스 상태(NORMAL/CAUTION/WARNING) 스냅샷을 제공한다.
 *
 * - PrometheusClient 로 직전 7일 평균 CPU/Mem/Storage 를 조회
 * - {@link ReportStatusCalculator#resolveHwStatus(Double, Double, Double)} 로 등급 판정
 * - prometheusJob 이 null/blank 인 device 는 제외({@link Device#hasPrometheusJob()})
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DeviceResourceStatusService {

  private final ClientRepository clientRepository;
  private final DeviceRepository deviceRepository;
  private final PrometheusClient prometheusClient;

  public DeviceResourceStatusListResponseDto query(UUID clientId, String statusFilter) {
    List<Client> clients = resolveClients(clientId);

    List<DeviceResourceStatusDto> items = new ArrayList<>();
    for (Client client : clients) {
      List<Device> devices = deviceRepository.findByClientAndIsDeletedIsFalse(client);
      for (Device device : devices) {
        if (!device.hasPrometheusJob()) {
          continue;
        }
        items.add(buildStatus(client, device, device.getPrometheusJob()));
      }
    }

    if (statusFilter != null && !statusFilter.isBlank()) {
      String filter = statusFilter.trim().toLowerCase();
      items = items.stream()
          .filter(item -> filter.equals(item.getStatus()))
          .toList();
    }

    Summary summary = summarize(items);
    return DeviceResourceStatusListResponseDto.builder()
        .summary(summary)
        .items(items)
        .build();
  }

  private List<Client> resolveClients(UUID clientId) {
    if (clientId == null) {
      return clientRepository.findAllActiveClients();
    }
    Client client = clientRepository.findByIdAndIsActiveIsTrueAndIsDeletedFalse(clientId);
    if (client == null) {
      return Collections.emptyList();
    }
    return List.of(client);
  }

  private DeviceResourceStatusDto buildStatus(Client client, Device device, String job) {
    Double cpu = prometheusClient.getWeeklyAvgCpu(job);
    Double mem = prometheusClient.getWeeklyAvgMem(job);
    String memUsage = prometheusClient.getMemUsageGiB(job);
    String memTotal = prometheusClient.getMemTotalGiB(job);
    Double storage = prometheusClient.getWeeklyAvgStorage(job);
    String storageTotal = prometheusClient.getStorageTotalGiB(job);

    return DeviceResourceStatusDto.builder()
        .clientId(client.getId())
        .clientName(client.getName())
        .clientDescription(client.getDescription())
        .deviceId(device.getId())
        .deviceName(device.getName())
        .prometheusJob(job)
        .cpu(cpu)
        .mem(mem)
        .memUsage(memUsage)
        .memTotal(memTotal)
        .storage(storage)
        .storageTotal(storageTotal)
        .status(ReportStatusCalculator.resolveHwStatus(cpu, mem, storage))
        .build();
  }

  private Summary summarize(List<DeviceResourceStatusDto> items) {
    int normal = 0;
    int caution = 0;
    int warning = 0;
    for (DeviceResourceStatusDto item : items) {
      switch (item.getStatus()) {
        case "warning" -> warning++;
        case "caution" -> caution++;
        default -> normal++;
      }
    }
    return Summary.builder()
        .totalDevices(items.size())
        .normalCount(normal)
        .cautionCount(caution)
        .warningCount(warning)
        .build();
  }
}
