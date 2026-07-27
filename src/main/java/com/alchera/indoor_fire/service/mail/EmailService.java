package com.alchera.indoor_fire.service.mail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmailService {
  private final JavaMailSender javaMailSender;

  // private static final String FROM_EMAIL = "jiyong.jeong@alcherainc.com";
  @Value("${aws.ses.from.mail}")
  private String FROM_EMAIL;

  @Value("${service.api.service.url}")
  private String SERVICE_API_URL;

  public void sendEmail(String to, String subject, String content) {
    try {
      MimeMessage message = javaMailSender.createMimeMessage();
      MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

      helper.setFrom(FROM_EMAIL);
      helper.setTo(to);
      helper.setSubject(subject);
      helper.setText(content, true); // true는 HTML 컨텐츠를 사용한다는 의미입니다.

      javaMailSender.send(message);
      // to 에게 subject 제목으로 메일을 발송 했다는 로그
      log.info("[Notification] Sent Email to: {}, subject: {}", to, subject);
    } catch (MessagingException e) {
      log.error("Failed to send email", e);
      throw new RuntimeException(e);
    }
  }

  public void sendEmailToUsers(List<String> toList, String subject, String content) {
    toList.forEach(to -> sendEmail(to, subject, content));
  }

  public void sendEmailWithAttachment(String to, String subject, String htmlContent,
                                      String attachmentName, byte[] attachmentBytes,
                                      String attachmentContentType) {
    try {
      MimeMessage message = javaMailSender.createMimeMessage();
      MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

      helper.setFrom(FROM_EMAIL);
      helper.setTo(to);
      helper.setSubject(subject);
      helper.setText(htmlContent, true);
      helper.addAttachment(attachmentName,
          new ByteArrayResource(attachmentBytes),
          attachmentContentType);

      javaMailSender.send(message);
      log.info("[Notification] Sent Email with attachment to: {}, subject: {}, file: {}",
          to, subject, attachmentName);
    } catch (MessagingException e) {
      log.error("Failed to send email with attachment", e);
      throw new RuntimeException(e);
    }
  }

  public void sendEmailToUsersWithAttachment(List<String> toList, String subject, String htmlContent,
                                             String attachmentName, byte[] attachmentBytes,
                                             String attachmentContentType) {
    toList.forEach(to -> sendEmailWithAttachment(to, subject, htmlContent,
        attachmentName, attachmentBytes, attachmentContentType));
  }

  public String getEmailContentFromFile(String templatePath, String tempPassword) {
    try {
      String template = new String(Files.readAllBytes(Paths.get(templatePath)), "UTF-8");
      String safePassword = escapeHtml(tempPassword);
      String redirectUrl = getServiceRedirectUrl();
      // return template.replace("{{TEMP_PASSWORD}}", safePassword);

      template = template.replace("{{TEMP_PASSWORD}}", safePassword);
      template = template.replace("{{SERVICE_REDIRECT_URL}}", redirectUrl);
      return template;
    } catch (IOException e) {
      throw new RuntimeException("이메일 템플릿 읽기 실패", e);
    }
  }

  private String getServiceRedirectUrl() {
    // 만약 SERVICE_API_URL 에 dev 가 포함되어 있다면, https://dev-firescout.example.com
    // 만약 SERVICE_API_URL 에 qa 가 포함되어 있다면, https://qa-firescout.example.com
    // 만약 SERVICE_API_URL 에 prod 가 포함되어 있다면, https://firescout.example.com
    if (SERVICE_API_URL.contains("dev")) {
      return "https://dev-firescout.example.com";
    } else if (SERVICE_API_URL.contains("qa")) {
      return "https://qa-firescout.example.com";
    } else
      return "https://firescout.example.com";
  }

  public static String escapeHtml(String str) {
    if (str == null)
      return null;
    return str.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;");
  }
}

// {{TEMP_PASSWORD}}