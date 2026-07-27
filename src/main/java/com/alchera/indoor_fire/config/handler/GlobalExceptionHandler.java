package com.alchera.indoor_fire.config.handler;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import com.alchera.indoor_fire.config.version.VersionHolder;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;

import lombok.extern.slf4j.Slf4j;

@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

  @ExceptionHandler(FireScoutError.class)
  public ResponseEntity<?> handleFireScoutError(FireScoutError ex) {

    Object body = new Object() {
      public String code = ex.getCode().name();
      public String message = ex.getMessage();
      public String version = ex.getVersion();
    };

    return ResponseEntity.status(ex.getCode().getHttpStatus()).body(body);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<?> handleException(Exception ex) {

    log.error("Exception occurred: {}", ex.getMessage(), ex);
    Object body = new Object() {
      // public String code = BaseResponseEnumCode.CODE_21.name();
      public String code = BaseResponseEnumCode.CODE_10.name();
      // public String message = BaseResponseEnumCode.CODE_21.getMessage();
      public String message = BaseResponseEnumCode.CODE_10.getMessage();

      public String version = VersionHolder.getVersion();
    };

    return ResponseEntity.status(BaseResponseEnumCode.CODE_10.getHttpStatus()).body(body);
  }

}
