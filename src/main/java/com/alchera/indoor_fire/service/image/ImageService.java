package com.alchera.indoor_fire.service.image;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLConnection;

import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Service;

import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ImageService {

  // Image Type Enum
  enum ImageType {
    JPEG("jpeg"),
    JPG("jpg"),
    PNG("png"),
    GIF("gif"),
    BMP("bmp"),
    UNKNOWN("unknown");

    private final String type;

    ImageType(String type) {
      this.type = type;
    }

    public String getType() {
      return type;
    }
  }

  public String detectImageType(byte[] image) throws FireScoutError {
    log.info("Detecting image type");

    if (image == null || image.length < 4) {
      log.error("Invalid image data");
      throw new FireScoutError(BaseResponseEnumCode.CODE_06);
    }

    String mimeType;
    String type;

    try {
      mimeType = detectMimeTypeUsingMagicNumber(image);
      log.info("Detected MIME type: " + mimeType);

      switch (mimeType) {
        case "image/jpeg":
          type = ImageType.JPEG.getType();
          break;
        case "image/png":
          type = ImageType.PNG.getType();
          break;
        case "image/gif":
          type = ImageType.GIF.getType();
          break;
        case "image/bmp":
          type = ImageType.BMP.getType();
          break;
        default:
          type = ImageType.UNKNOWN.getType();
          break;
      }

    } catch (Exception e) {
      log.error("Error detecting image type: " + e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_06);
    }

    return type;
  }

  private String detectMimeTypeUsingMagicNumber(byte[] data) {
    // JPEG 시그니처 (FF D8 FF)
    if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
      return "image/jpeg";
    }
    // PNG 시그니처 (89 50 4E 47)
    if ((data[0] & 0xFF) == 0x89 && (data[1] & 0xFF) == 0x50 && (data[2] & 0xFF) == 0x4E && (data[3] & 0xFF) == 0x47) {
      return "image/png";
    }
    // GIF 시그니처 (47 49 46)
    if ((data[0] & 0xFF) == 0x47 && (data[1] & 0xFF) == 0x49 && (data[2] & 0xFF) == 0x46) {
      return "image/gif";
    }
    // BMP 시그니처 (42 4D)
    if ((data[0] & 0xFF) == 0x42 && (data[1] & 0xFF) == 0x4D) {
      return "image/bmp";
    }

    return "unknown";
  }

  public byte[] resizeImage(byte[] image, int width, int height) throws FireScoutError {
    log.info("Resizing image to width: " + width + " and height: " + height);

    try {
      ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(image);
      ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

      // Thumbnailator를 사용하여 리사이즈
      Thumbnails.of(byteArrayInputStream)
          .size(width, height) // 크기 리사이즈
          .outputFormat("png") // PNG 포맷으로 저장
          .toOutputStream(byteArrayOutputStream); // ByteArrayOutputStream에 저장

      return byteArrayOutputStream.toByteArray();
    } catch (IOException e) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_06);
    }
  }

  public byte[] convertImageType(byte[] image, String type) throws FireScoutError {
    log.info("Converting image type to: " + type);

    try {
      ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(image);
      ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

      // Thumbnailator를 사용하여 이미지 변환
      Thumbnails.of(byteArrayInputStream)
          .scale(1) // 원본 크기
          .outputFormat(type) // 원하는 포맷으로 변환
          .toOutputStream(byteArrayOutputStream);

      return byteArrayOutputStream.toByteArray();
    } catch (IOException e) {
      log.error("Error converting image type: " + e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_06);
    } catch (Exception e) {
      log.error("Error converting image type: " + e.getMessage());
      throw new FireScoutError(BaseResponseEnumCode.CODE_06);
    }
  }
}
