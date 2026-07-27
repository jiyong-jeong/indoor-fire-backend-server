package com.alchera.indoor_fire.service.s3;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.time.Duration;
import java.util.Date;

import org.springframework.core.io.Resource;

import java.util.List;
import java.util.ArrayList;

import org.apache.commons.io.IOUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.amazonaws.HttpMethod;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.model.GeneratePresignedUrlRequest;
import com.amazonaws.services.s3.model.ListObjectsRequest;
import com.amazonaws.services.s3.model.ListObjectsV2Request;
import com.amazonaws.services.s3.model.ListObjectsV2Result;
import com.amazonaws.services.s3.model.ObjectListing;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.S3Object;
import com.amazonaws.services.s3.model.S3ObjectSummary;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class S3Service {
  private final AmazonS3 amazonS3;

  public S3Service(AmazonS3 amazonS3) {
    this.amazonS3 = amazonS3;
  }

  // 기존 메서드들...
  public void putObject(String bucketName, String key, byte[] content) {
    InputStream inputStream = new ByteArrayInputStream(content);
    ObjectMetadata metadata = new ObjectMetadata();
    /*
     * 현재는 JPEG로 고정되어 있지만, 필요에 따라 다른 형식으로 변경할 수 있도록 추후 수정 필요
     */
    metadata.setContentType("image/jpeg");
    metadata.setContentLength(content.length);
    amazonS3.putObject(bucketName, key, inputStream, metadata);
  }

  public void storeFiles(List<MultipartFile> files, String bucketName, String prefix) {
    for (MultipartFile file : files) {
      String key = prefix + "/" + file.getOriginalFilename();
      try {
        putObject(bucketName, key, file.getBytes());
      } catch (IOException e) {
        log.error("Failed to store file: {}", key);
      }
    }
  }

  public void copyDirectory(String sourceBucketName, String sourcePrefix, String destinationBucketName,
      String destinationPrefix) {
    ListObjectsRequest listObjectsRequest = new ListObjectsRequest()
        .withBucketName(sourceBucketName)
        .withPrefix(sourcePrefix + "/");

    ObjectListing objectListing;

    do {
      objectListing = amazonS3.listObjects(listObjectsRequest);

      for (S3ObjectSummary summary : objectListing.getObjectSummaries()) {
        String key = summary.getKey().replace(sourcePrefix, destinationPrefix);
        amazonS3.copyObject(sourceBucketName, summary.getKey(), destinationBucketName, key);
      }

      listObjectsRequest.setMarker(objectListing.getNextMarker());
    } while (objectListing.isTruncated());
  }

  public void moveDirectory(String sourceBucketName, String sourcePrefix, String destinationBucketName,
      String destinationPrefix) {
    copyDirectory(sourceBucketName, sourcePrefix, destinationBucketName, destinationPrefix);
    deleteDirectory(sourceBucketName, sourcePrefix);
  }

  public List<String> getObjectList(String bucketName, String prefix) {
    List<String> list = new ArrayList<>();
    ListObjectsRequest listObjectsRequest = new ListObjectsRequest()
        .withBucketName(bucketName)
        .withPrefix(prefix + "/");

    ObjectListing objectListing;

    do {
      objectListing = amazonS3.listObjects(listObjectsRequest);

      list.addAll(objectListing.getObjectSummaries().stream()
          .map(S3ObjectSummary::getKey)
          .toList());

      listObjectsRequest.setMarker(objectListing.getNextMarker());
    } while (objectListing.isTruncated());

    return list;
  }

  public List<Resource> getFileListInDirectory(String bucketName, String prefix) throws IOException {
    List<Resource> resources = new ArrayList<>();
    ListObjectsRequest listObjectsRequest = new ListObjectsRequest()
        .withBucketName(bucketName)
        .withPrefix(prefix + "/");

    ObjectListing objectListing;

    do {
      objectListing = amazonS3.listObjects(listObjectsRequest);

      for (S3ObjectSummary summary : objectListing.getObjectSummaries()) {
        S3Object s3Object = amazonS3.getObject(bucketName, summary.getKey());
        try (InputStream inputStream = s3Object.getObjectContent()) {
          byte[] content = IOUtils.toByteArray(inputStream);
          String fileName = summary.getKey().replace(prefix + "/", "");

          resources.add(new ByteArrayResource(content) {
            @Override
            public String getFilename() {
              return fileName;
            }
          });
        }
      }

      listObjectsRequest.setMarker(objectListing.getNextMarker());
    } while (objectListing.isTruncated());

    return resources;
  }

  public List<String> getSubDirectoris(String bucketName, String prefix) {
    List<String> list = new ArrayList<>();
    ListObjectsV2Request listObjectsRequest = new ListObjectsV2Request()
        .withBucketName(bucketName)
        .withPrefix(prefix + "/")
        .withDelimiter("/");

    ListObjectsV2Result result;

    do {
      result = amazonS3.listObjectsV2(listObjectsRequest);

      list.addAll(result.getCommonPrefixes().stream()
          .map(commonPrefix -> commonPrefix.replace(prefix + "/", "").replace("/", ""))
          .filter(commonPrefix -> commonPrefix.matches("^[0-9]*$"))
          .toList());

      listObjectsRequest.setContinuationToken(result.getNextContinuationToken());
    } while (result.isTruncated());

    return list;
  }

  public boolean existDirectory(String bucketName, String prefix) {
    ListObjectsV2Request listObjectsRequest = new ListObjectsV2Request()
        .withBucketName(bucketName)
        .withPrefix(prefix + "/");

    ListObjectsV2Result objectListing = amazonS3.listObjectsV2(listObjectsRequest);

    return objectListing.getObjectSummaries().size() > 0;
  }

  public void deleteObject(String bucketName, String key) {
    try {
      amazonS3.deleteObject(bucketName, key);
    } catch (Exception e) {
      log.error("Failed to delete object: {}", key);
    }
  }

  public void deleteDirectory(String bucketName, String prefix) {
    ListObjectsRequest listObjectsRequest = new ListObjectsRequest()
        .withBucketName(bucketName)
        .withPrefix(prefix + "/");

    ObjectListing objectListing;

    do {
      objectListing = amazonS3.listObjects(listObjectsRequest);

      for (S3ObjectSummary summary : objectListing.getObjectSummaries()) {
        amazonS3.deleteObject(bucketName, summary.getKey());
      }

      listObjectsRequest.setMarker(objectListing.getNextMarker());
    } while (objectListing.isTruncated());
  }

  public byte[] getObject(String bucketName, String key) {
    S3Object s3Object = amazonS3.getObject(bucketName, key);
    try (InputStream inputStream = s3Object.getObjectContent()) {
      return IOUtils.toByteArray(inputStream);
    } catch (IOException e) {
      log.error("Failed to get object: {}", key);
      return null;
    }
  }

  // === 추가된 Presigned URL 메서드들 ===

  /**
   * 다운로드용 Presigned URL 생성
   * 
   * @param bucketName S3 버킷 이름
   * @param key        객체 키 (파일 경로)
   * @param expiration 만료 시간
   * @return Presigned URL 문자열
   */
  public String generatePresignedGetUrl(String bucketName, String key, Duration expiration) {
    try {
      // 파라미터 로깅
      log.info("Generating presigned URL - Bucket: '{}', Key: '{}'", bucketName, key);

      // 버킷 이름 검증
      if (bucketName.contains("/")) {
        throw new IllegalArgumentException("Invalid bucket name. Bucket name should not contain '/'");
      }

      // 객체 존재 확인
      boolean objectExists = amazonS3.doesObjectExist(bucketName, key);
      log.info("Object exists: {}", objectExists);

      if (!objectExists) {
        throw new RuntimeException("Object does not exist: " + key);
      }

      Date expiry = new Date(System.currentTimeMillis() + expiration.toMillis());

      GeneratePresignedUrlRequest generatePresignedUrlRequest = new GeneratePresignedUrlRequest(bucketName, key)
          .withMethod(HttpMethod.GET)
          .withExpiration(expiry);

      URL presignedUrl = amazonS3.generatePresignedUrl(generatePresignedUrlRequest);

      log.info("Successfully generated presigned GET URL");
      return presignedUrl.toString();

    } catch (Exception e) {
      log.error("Failed to generate presigned GET URL - Bucket: '{}', Key: '{}'", bucketName, key, e);
      throw new RuntimeException("Failed to generate presigned URL: " + e.getMessage(), e);
    }
  }

  /**
   * 업로드용 Presigned URL 생성
   * 
   * @param bucketName  S3 버킷 이름
   * @param key         객체 키 (파일 경로)
   * @param expiration  만료 시간
   * @param contentType 콘텐츠 타입
   * @return Presigned URL 문자열
   */
  public String generatePresignedPutUrl(String bucketName, String key, Duration expiration, String contentType) {
    try {
      Date expiry = new Date(System.currentTimeMillis() + expiration.toMillis());

      GeneratePresignedUrlRequest generatePresignedUrlRequest = new GeneratePresignedUrlRequest(bucketName, key)
          .withMethod(HttpMethod.PUT)
          .withExpiration(expiry);

      // 콘텐츠 타입이 제공된 경우 헤더에 추가
      if (contentType != null && !contentType.isEmpty()) {
        generatePresignedUrlRequest.addRequestParameter("Content-Type", contentType);
      }

      URL presignedUrl = amazonS3.generatePresignedUrl(generatePresignedUrlRequest);

      log.debug("Generated presigned PUT URL for key: {} with expiration: {}", key, expiry);
      return presignedUrl.toString();

    } catch (Exception e) {
      log.error("Failed to generate presigned PUT URL for key: {}", key, e);
      throw new RuntimeException("Failed to generate presigned URL", e);
    }
  }

  /**
   * 업로드용 Presigned URL 생성 (기본 콘텐츠 타입)
   * 
   * @param bucketName S3 버킷 이름
   * @param key        객체 키 (파일 경로)
   * @param expiration 만료 시간
   * @return Presigned URL 문자열
   */
  public String generatePresignedPutUrl(String bucketName, String key, Duration expiration) {
    return generatePresignedPutUrl(bucketName, key, expiration, "application/octet-stream");
  }

  /**
   * 디렉토리 내 모든 파일들에 대한 Presigned URL 목록 생성
   * 
   * @param bucketName S3 버킷 이름
   * @param prefix     디렉토리 프리픽스
   * @param expiration 만료 시간
   * @return 파일명과 Presigned URL의 매핑
   */
  public List<FileUrl> generatePresignedUrlsForDirectory(String bucketName, String prefix, Duration expiration) {
    List<FileUrl> fileUrls = new ArrayList<>();

    try {
      List<String> objectKeys = getObjectList(bucketName, prefix);

      for (String objectKey : objectKeys) {
        String presignedUrl = generatePresignedGetUrl(bucketName, objectKey, expiration);
        String fileName = objectKey.replace(prefix + "/", "");

        fileUrls.add(new FileUrl(fileName, objectKey, presignedUrl));
      }

      log.info("Generated {} presigned URLs for directory: {}", fileUrls.size(), prefix);
      return fileUrls;

    } catch (Exception e) {
      log.error("Failed to generate presigned URLs for directory: {}", prefix, e);
      throw new RuntimeException("Failed to generate presigned URLs for directory", e);
    }
  }

  /**
   * 파일 URL 정보를 담는 내부 클래스
   */
  public static class FileUrl {
    private final String fileName;
    private final String objectKey;
    private final String presignedUrl;

    public FileUrl(String fileName, String objectKey, String presignedUrl) {
      this.fileName = fileName;
      this.objectKey = objectKey;
      this.presignedUrl = presignedUrl;
    }

    public String getFileName() {
      return fileName;
    }

    public String getObjectKey() {
      return objectKey;
    }

    public String getPresignedUrl() {
      return presignedUrl;
    }
  }
}