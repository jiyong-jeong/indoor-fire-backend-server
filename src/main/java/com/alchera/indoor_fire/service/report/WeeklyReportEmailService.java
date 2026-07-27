package com.alchera.indoor_fire.service.report;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.types.ReportSendStatus;
import com.alchera.indoor_fire.dto.report.WeeklyReportDto;
import com.alchera.indoor_fire.service.mail.EmailService;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class WeeklyReportEmailService {

    private final EmailService emailService;
    private final ObjectMapper objectMapper;

    @Value("${email.weekly-report.template.path:./src/main/resources/email/weekly-report-template.html}")
    private String templatePath;

    private static final String EMAIL_BODY_HTML = """
        <div style="font-family:'Apple SD Gothic Neo','Malgun Gothic',Arial,sans-serif;font-size:14px;line-height:1.7;color:#333;">
          <p>안녕하세요, 주식회사 알체라입니다.</p>
          <p>항상 저희 파이어스카우트 서비스를 이용해 주셔서 감사합니다.</p>
          <p>
            이번 주 운영 현황을 정리하여 보고드립니다.<br>
            첨부 파일을 다운로드하신 후 클릭하여 열어보시면 브라우저에서도 바로 확인하실 수 있습니다.
          </p>
          <p>주요 내용으로는 이번 주 관제 카메라 현황, 탐지 알람 처리 결과, 장비 운영 상태가 포함되어 있습니다.</p>
          <p>문의사항이 있으시면 해당 메일(<a href="mailto:fs.cs@alcherainc.com">fs.cs@alcherainc.com</a>)로 언제든지 연락 주시기 바랍니다.</p>
          <p>감사합니다.</p>
          <p>주식회사 알체라 드림.</p>
        </div>
        """;

    public WeeklyReportSendResult send(WeeklyReportDto reportDto, List<String> recipients) {
        String subject = buildSubject(reportDto);
        String attachmentName = buildAttachmentName(reportDto);
        LocalDateTime sentAt = LocalDateTime.now();

        if (recipients == null || recipients.isEmpty()) {
            log.warn("No recipients for weekly report: client={}", reportDto.getMeta().getSiteName());
            return WeeklyReportSendResult.builder()
                .status(ReportSendStatus.SKIPPED)
                .errorMessage("No recipients configured")
                .subject(subject)
                .attachmentName(attachmentName)
                .sentAt(sentAt)
                .build();
        }

        try {
            String json = objectMapper.writeValueAsString(reportDto);
            String reportHtml = renderTemplate(json);

            emailService.sendEmailToUsersWithAttachment(
                recipients,
                subject,
                EMAIL_BODY_HTML,
                attachmentName,
                reportHtml.getBytes(StandardCharsets.UTF_8),
                "text/html; charset=UTF-8");
            log.info("Sent weekly report email to {} recipients for client={}",
                recipients.size(), reportDto.getMeta().getSiteName());

            return WeeklyReportSendResult.builder()
                .status(ReportSendStatus.SUCCESS)
                .subject(subject)
                .attachmentName(attachmentName)
                .sentAt(sentAt)
                .build();
        } catch (Exception e) {
            log.error("Failed to send weekly report email for client={}: {}",
                reportDto.getMeta().getSiteName(), e.getMessage(), e);
            return WeeklyReportSendResult.builder()
                .status(ReportSendStatus.FAILED)
                .errorMessage(e.getMessage())
                .subject(subject)
                .attachmentName(attachmentName)
                .sentAt(sentAt)
                .build();
        }
    }

    public String renderHtml(WeeklyReportDto reportDto) throws Exception {
        String json = objectMapper.writeValueAsString(reportDto);
        return renderTemplate(json);
    }

    private String buildSubject(WeeklyReportDto reportDto) {
        String subjectStart = reportDto.getMeta().getPeriodStart().replace("-", ".");
        String subjectEnd = reportDto.getMeta().getPeriodEnd().replace("-", ".");
        return String.format("[파이어스카우트] 주간 서비스 운영 보고 (%s – %s)",
            subjectStart, subjectEnd);
    }

    private String buildAttachmentName(WeeklyReportDto reportDto) {
        return String.format("%s_%s~%s.html",
            reportDto.getMeta().getSiteName(),
            reportDto.getMeta().getPeriodStart(),
            reportDto.getMeta().getPeriodEnd());
    }

    private String renderTemplate(String reportDataJson) throws IOException {
        String template = Files.readString(Paths.get(templatePath));
        return template.replace("{{REPORT_DATA_JSON}}", reportDataJson);
    }
}
