package com.alchera.indoor_fire.service.s3;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Event;
import com.alchera.indoor_fire.database.entity.InferenceLog;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class SpecificS3Service {
  private final S3Service s3Service;

  private final String currentDirectoryName = "current";
  private final String inferenceLogDirectoryName = "inference-logs";
  private final String eventDirectoryName = "events";
  private final String hitlDirectoryName = "hitl";

  @Value("${cloud.storage.s3.bucket.name}")
  private String bucketName;

  @Value("${fire.event.logo.path}")
  private String eventLogoPath;

  public SpecificS3Service(S3Service s3Service) {
    this.s3Service = s3Service;
  }

  public String uploadCurrentImage(byte[] imageData, Camera camera) throws FireScoutError {
    String cameraId = camera.getId().toString();
    String clientId = camera.getDevice().getClient().getId().toString();

    String filePath = currentDirectoryName + "/" + clientId + "/" + cameraId;

    try {
      s3Service.putObject(bucketName, filePath, imageData);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }

    return filePath;
  }

  public String uploadHitlImage(byte[] imageData, Camera camera) throws FireScoutError {
    String cameraId = camera.getId().toString();
    String clientId = camera.getDevice().getClient().getId().toString();
    // System.currentTimeMillis() to String
    String timestamp = String.valueOf(System.currentTimeMillis());

    String filePath = hitlDirectoryName + "/" + clientId + "/" + cameraId + "/" + timestamp;

    try {
      s3Service.putObject(bucketName, filePath, imageData);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }

    return filePath;
  }

  public byte[] getCurrentImage(Camera camera) throws FireScoutError {
    String cameraId = camera.getId().toString();
    String clientId = camera.getDevice().getClient().getId().toString();

    String filePath = currentDirectoryName + "/" + clientId + "/" + cameraId;

    try {
      return s3Service.getObject(bucketName, filePath);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  public byte[] getCurrentImageLegacy(Camera camera) throws FireScoutError {
    String cameraId = camera.getId().toString();
    String clientId = camera.getDevice().getClient().getId().toString();
    String currentCameraImagePath = currentDirectoryName + "/" + clientId + "/" + cameraId;

    try {
      return s3Service.getObject(bucketName, currentCameraImagePath);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  public String uploadInferenceLogImage(byte[] imageData, InferenceLog inferenceLog,
      Camera camera)
      throws FireScoutError {
    String infernceLogId = inferenceLog.getId().toString();
    String cameraId = camera.getId().toString();
    String clientId = camera.getDevice().getClient().getId().toString();
    String detectionTime = LocalDateTime.ofInstant(
        Instant.ofEpochMilli(
            inferenceLog.getCaptureStartTimestamp() != null ? inferenceLog.getCaptureStartTimestamp()
                : System.currentTimeMillis()),
        ZoneId.systemDefault()).plusHours(9)
        .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    String year = detectionTime.substring(0, 4);
    String month = detectionTime.substring(5, 7);
    String day = detectionTime.substring(8, 10);
    String filePath = inferenceLogDirectoryName + "/" + clientId + "/" + cameraId + "/"
        + year + "/" + month + "/" + day + "/" + infernceLogId;

    try {
      s3Service.putObject(bucketName, filePath, imageData);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
    return bucketName + "/" + filePath;
  }

  public String uploadEventImage(byte[] imageData, Event event) throws FireScoutError {
    Camera camera = event.getCamera();
    String cameraId = camera.getId().toString();
    String clientId = camera.getDevice().getClient().getId().toString();
    String eventId = event.getId().toString();
    String eventCreatedTime = event.getEventTime()
        .atZone(ZoneId.systemDefault()).plus(java.time.Duration.ofHours(9))
        .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    // Extract year, month, and day from the eventCreatedTime
    String year = eventCreatedTime.substring(0, 4);
    String month = eventCreatedTime.substring(5, 7);
    String day = eventCreatedTime.substring(8, 10);

    String filePath = eventDirectoryName + "/" + clientId + "/" + cameraId + "/"
        + year + "/" + month + "/" + day + "/" + eventId;

    try {
      s3Service.putObject(bucketName, filePath, imageData);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
    return filePath;
  }

  public byte[] getEventImage(Event event) throws FireScoutError {
    String imagePath = event.getImagePath();
    try {
      return s3Service.getObject(bucketName, imagePath);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  public byte[] getImageByPath(String imagePath) throws FireScoutError {
    try {
      return s3Service.getObject(bucketName, imagePath);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }

  public String generatePresignedImageUrlPath(String imagePath) throws FireScoutError {
    try {
      // 만료일 1 day
      Duration expiration = Duration.ofDays(1);
      return s3Service.generatePresignedGetUrl(bucketName, imagePath, expiration);
    } catch (Exception e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_10);
    }
  }
}
