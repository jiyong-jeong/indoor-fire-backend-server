package com.alchera.indoor_fire.dto.response.common;

import org.springframework.http.HttpStatusCode;

public enum BaseResponseEnumCode {

  // 응답 코드 개편 작업 수행 (250428, 정지용) : 추후 검증 완료시 주석 제거 예정

  SUCCESS(0, "Success", 200),

  /*
   * CODE_01(1, "Invalid request", 400)
   * CODE_24(23, "Firebase token is already registered", 400)
   * CODE_28(27, "Requested Image is invalid", 400)
   * CODE_29(28, "Requested Client is already registered", 400)
   * CODE_30(29, "Requested Account is already registered", 400)
   */
  CODE_01(1, "Invalid request", 400),

  /*
   * CODE_02(2, "Unauthorized", 401)
   */
  CODE_02(2, "Unauthorized", 401),

  /*
   * CODE_07(7, "Invalid token", 401)
   * CODE_08(8, "Expired token", 401)
   */
  CODE_03(3, "Token Error, Please login again", 401),

  /*
   * CODE_09(9, "Invalid user", 401)
   * CODE_10(10, "Invalid password", 401)
   * CODE_11(11, "Invalid client", 401)
   * CODE_12(12, "Invalid loginId", 401)
   * CODE_13(13, "Wrong password", 401)
   */
  CODE_04(4, "Login Error, Please check your login credentials", 401),

  /*
   * CODE_03(3, "Forbidden", 403)
   */
  CODE_05(5, "Forbidden", 403),

  /*
   * CODE_04(4, "Not found", 404)
   * CODE_25(24, "Cannot find the requested image", 404)
   */
  CODE_06(6, "Not found", 404),

  /*
   * CODE_14(13, "Requested Account not found", 404)
   * CODE_15(14, "Requested User not found", 404)
   * CODE_16(15, "Requested Client not found", 404)
   * CODE_17(13, "Requested Camera not found", 404)
   * CODE_18(17, "Requested Event not found", 404)
   */
  CODE_07(7, "Requested Resource not found", 404),

  /*
   * CODE_19(18, "Requested Notification not found", 404)
   * CODE_20(19, "Firebase token not found", 404)
   */
  CODE_08(8, "Notification not found", 404),
  /*
   * CODE_05(5, "Internal server error", 500)
   */
  CODE_09(9, "Internal server error", 500),

  /*
   * CODE_21(20, "Requested Process is Failed", 500)
   * CODE_22(21, "Requested Notification is Failed", 500)
   * CODE_23(22, "Image upload is failed", 500)
   * CODE_26(25, "Inferenece Server Request Failed", 500)
   * CODE_27(26, "Fire Detection Failed", 500)
   */
  CODE_10(10, "Requested Process is Failed", 500),

  /*
   * CODE_06(6, "Service unavailable", 503)
   */
  CODE_11(11, "Service unavailable", 503),

  /*
   * new
   */
  CODE_12(12, "Session conflict, your account is logged in from another device", 409),

  /*
   * CODE_13(13, "Event interval is too short", 409)
   */
  CODE_13(13, "Event interval is too short", 409);

  public final int code;
  public final String message;
  public final int httpStatus;

  BaseResponseEnumCode() {
    this.code = 0;
    this.message = "Success";
    this.httpStatus = HttpStatusCode.valueOf(code).value();
  }

  BaseResponseEnumCode(int code, String message, int httpStatus) {
    this.code = code;
    this.message = message;
    this.httpStatus = HttpStatusCode.valueOf(httpStatus).value();
  }

  public static String getMessage(int code) {
    for (BaseResponseEnumCode responseCode : BaseResponseEnumCode.values()) {
      if (responseCode.code == code) {
        return responseCode.message;
      }
    }
    return null;
  }

  public String getMessage() {
    return message;
  }

  public static int getHttpStatus(int code) {
    for (BaseResponseEnumCode responseCode : BaseResponseEnumCode.values()) {
      if (responseCode.code == code) {
        return responseCode.httpStatus;
      }
    }
    return 0;
  }

  public int getHttpStatus() {
    return httpStatus;
  }

  public static BaseResponseEnumCode getResponseCode(int code) {
    for (BaseResponseEnumCode responseCode : BaseResponseEnumCode.values()) {
      if (responseCode.code == code) {
        return responseCode;
      }
    }
    return null;
  }

  public int getCode() {
    return code;
  }

}
