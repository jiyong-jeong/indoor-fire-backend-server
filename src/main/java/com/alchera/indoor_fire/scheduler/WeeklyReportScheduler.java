package com.alchera.indoor_fire.scheduler;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.database.repository.ClientRepository;
import com.alchera.indoor_fire.database.repository.DeviceRepository;
import com.alchera.indoor_fire.database.repository.UserRepository;
import com.alchera.indoor_fire.database.types.ReportTriggerType;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto;
import com.alchera.indoor_fire.service.report.NoDataClientEvaluator;
import com.alchera.indoor_fire.service.report.NoDataClientEvaluator.NoDataDecision;
import com.alchera.indoor_fire.service.report.PrometheusClient;
import com.alchera.indoor_fire.service.report.PrometheusClient.TargetHealth;
import com.alchera.indoor_fire.service.report.RecipientInfo;
import com.alchera.indoor_fire.service.report.WeeklyReportBuilder;
import com.alchera.indoor_fire.service.report.WeeklyReportDispatchOutcome;
import com.alchera.indoor_fire.service.report.WeeklyReportDispatchSummary;
import com.alchera.indoor_fire.service.report.WeeklyReportEmailService;
import com.alchera.indoor_fire.service.report.WeeklyReportHistoryService;
import com.alchera.indoor_fire.service.report.WeeklyReportSendResult;
import com.alchera.indoor_fire.service.report.WeeklyReportSummaryNotifier;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class WeeklyReportScheduler {

    private final ClientRepository clientRepository;
    private final DeviceRepository deviceRepository;
    private final UserRepository userRepository;
    private final WeeklyReportBuilder weeklyReportBuilder;
    private final WeeklyReportEmailService weeklyReportEmailService;
    private final WeeklyReportHistoryService weeklyReportHistoryService;
    private final WeeklyReportSummaryNotifier weeklyReportSummaryNotifier;
    private final PrometheusClient prometheusClient;

    public void sendReports(LocalDate startDate, LocalDate endDate) {
        sendReports(startDate, endDate, ReportTriggerType.SCHEDULED);
    }

    public void sendReports(LocalDate startDate, LocalDate endDate, ReportTriggerType triggerType) {
        List<Client> clients = clientRepository.findAllActiveClients();
        log.info("Sending weekly reports for {} clients, period={} ~ {}, trigger={}",
            clients.size(), startDate, endDate, triggerType);

        // FSIF-1437: 고객사별 발송 결과를 집계해 발송 완료 후 Slack 요약 노티를 1회 발송한다.
        WeeklyReportDispatchSummary summary = new WeeklyReportDispatchSummary(startDate, endDate);

        // FSIF-1464: '데이터 미수집' 판정의 실시간 신호(Prometheus target health)는 발송 1회당 한 번만 조회한다.
        TargetHealth targetHealth = prometheusClient.getTargetHealth();
        // 안전장치 발동 여부를 운영자가 로그로 확인할 수 있게 한다: up 인 target 이 하나도 없으면(전체 스크레이프 장애 추정)
        // 미수집 판정을 전 고객사에 대해 보류(발송 유지)한다(fail-open).
        if (targetHealth == null || !targetHealth.hasHealthySignal()) {
            log.warn("Weekly report: Prometheus target health has no up signal (reachable={}, healthyJobs={}); "
                + "withholding no-data skip for all clients (fail-open).",
                targetHealth != null && targetHealth.reachable(),
                targetHealth == null ? 0 : targetHealth.healthyJobs().size());
        }

        for (Client client : clients) {
            // FSIF-1445/1464: 시운전(commissioning) 고객사는 무조건 이메일을 발송하지 않는다(담당자 답변 7).
            // 리포트를 수신할 사용자가 아직 없는 상태가 정상이므로 발송 결과 요약에서도 완전히 제외한다.
            // 운영자가 라이브 고객사를 재시운전 상태로 되돌린 경우 리포트가 조용히 끊기지 않도록 로그로 남긴다(FSIF-1464 리뷰 반영).
            if (Boolean.TRUE.equals(client.getIsCommissioningMode())) {
                log.info("Skip weekly report for client={} — commissioning mode (email suppressed).",
                    client.getName());
                continue;
            }
            try {
                List<Device> devices = deviceRepository.findByClientAndIsDeletedIsFalse(client);
                WeeklyReportDto reportDto = weeklyReportBuilder.build(client.getId(), startDate, endDate);

                // FSIF-1464: 데이터 미수집 고객사는 HW 리소스가 empty view 로 나가므로 이메일을 아예 발송하지 않고,
                // 운영자 디버깅을 위해 미수집 device 명단과 함께 노티에 별도 표기한다(담당자 답변 3·6).
                NoDataDecision noData = NoDataClientEvaluator.evaluate(devices, reportDto, targetHealth);
                if (noData.isNoData()) {
                    // 미발송 사유를 '데이터 미수집'(job 있으나 무데이터)과 '판정 제외'(모니터링 device 전무)로
                    // 나눠 요약 노티에 별도 집계한다(FSIF-1464, 2026-07-14 피드백).
                    log.info("Skip weekly report for client={} — {}, devices={}",
                        client.getName(),
                        noData.isUnassigned() ? "no monitored device (unassigned)" : "data not collected",
                        noData.getNoDataDevices());
                    summary.add(noData.isUnassigned()
                        ? WeeklyReportDispatchOutcome.skippedUnassigned(client, noData.getNoDataDevices())
                        : WeeklyReportDispatchOutcome.skippedNoData(client, noData.getNoDataDevices()));
                    continue;
                }

                WeeklyReportSendResult result =
                    dispatch(client, startDate, endDate, reportDto, getRegisteredRecipients(client), triggerType);
                summary.add(WeeklyReportDispatchOutcome.classify(client, devices, reportDto, result));
            } catch (Exception e) {
                log.error("Failed to send weekly report for client={}: {}",
                    client.getName(), e.getMessage(), e);
                summary.add(WeeklyReportDispatchOutcome.error(client, e.getMessage()));
            }
        }

        weeklyReportSummaryNotifier.notifyResult(summary);
    }

    public void sendReportForClient(Client client, LocalDate startDate, LocalDate endDate) {
        sendReportForClient(client, startDate, endDate, ReportTriggerType.SCHEDULED);
    }

    public void sendReportForClient(Client client, LocalDate startDate, LocalDate endDate,
                                     ReportTriggerType triggerType) {
        WeeklyReportDto reportDto = weeklyReportBuilder.build(client.getId(), startDate, endDate);
        dispatch(client, startDate, endDate, reportDto, getRegisteredRecipients(client), triggerType);
    }

    public WeeklyReportDto sendReportForClientId(UUID clientId, LocalDate startDate, LocalDate endDate,
                                                  List<String> customEmails, ReportTriggerType triggerType) {
        Client client = clientRepository.findByIdAndIsActiveIsTrueAndIsDeletedFalse(clientId);
        WeeklyReportDto reportDto = weeklyReportBuilder.build(clientId, startDate, endDate);
        List<RecipientInfo> recipients = (customEmails != null)
            ? resolveCustomRecipients(client, customEmails)
            : getRegisteredRecipients(client);
        dispatch(client, startDate, endDate, reportDto, recipients, triggerType);
        return reportDto;
    }

    private WeeklyReportSendResult dispatch(Client client,
                          LocalDate startDate,
                          LocalDate endDate,
                          WeeklyReportDto reportDto,
                          List<RecipientInfo> recipients,
                          ReportTriggerType triggerType) {
        List<String> emails = toEmailList(recipients);
        WeeklyReportSendResult result = weeklyReportEmailService.send(reportDto, emails);
        weeklyReportHistoryService.record(
            client.getId(),
            client.getName(),
            startDate,
            endDate,
            recipients,
            reportDto,
            result,
            triggerType);
        return result;
    }

    public List<String> getRecipients(UUID clientId) {
        Client client = clientRepository.findByIdAndIsActiveIsTrueAndIsDeletedFalse(clientId);
        return toEmailList(getRegisteredRecipients(client));
    }

    private List<RecipientInfo> getRegisteredRecipients(Client client) {
        Map<String, RecipientInfo> dedup = new LinkedHashMap<>();
        for (User user : userRepository.findByClientAndIsActiveTrueAndIsDeletedFalse(client)) {
            String email = normalizeEmail(user.getEmail());
            if (email == null) continue;
            dedup.putIfAbsent(email, RecipientInfo.of(user.getId(), email));
        }
        return new ArrayList<>(dedup.values());
    }

    private List<RecipientInfo> resolveCustomRecipients(Client client, List<String> emails) {
        Map<String, UUID> userIdByEmail = new HashMap<>();
        if (client != null) {
            for (User user : userRepository.findByClientAndIsDeletedFalse(client)) {
                String email = normalizeEmail(user.getEmail());
                if (email != null) {
                    userIdByEmail.putIfAbsent(email, user.getId());
                }
            }
        }
        Map<String, RecipientInfo> dedup = new LinkedHashMap<>();
        for (String raw : emails) {
            String email = normalizeEmail(raw);
            if (email == null) continue;
            dedup.putIfAbsent(email, RecipientInfo.of(userIdByEmail.get(email), email));
        }
        return new ArrayList<>(dedup.values());
    }

    private String normalizeEmail(String email) {
        if (email == null) return null;
        String trimmed = email.trim().toLowerCase();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private List<String> toEmailList(List<RecipientInfo> recipients) {
        if (recipients == null || recipients.isEmpty()) {
            return List.of();
        }
        List<String> emails = new ArrayList<>(recipients.size());
        for (RecipientInfo info : recipients) {
            if (info != null && info.getEmail() != null) {
                emails.add(info.getEmail());
            }
        }
        return emails;
    }
}
