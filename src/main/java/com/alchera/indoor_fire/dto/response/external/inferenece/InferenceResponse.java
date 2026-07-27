package com.alchera.indoor_fire.dto.response.external.inferenece;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;

@Getter
@Setter
@Slf4j
@ToString
public class InferenceResponse {
  private Data data;

  /*
   * return {
   * "fire_detected": result["fire_detected"],
   * "confidence": result["confidence"],
   * "actual_confidence": result["actual_confidence"],
   * # "above_threshold": result["confidence"] > self.confidence_threshold,
   * "raw_response": result["raw_response"],
   * "process_time": result["process_time"]
   * }
   */
  public static class Data {
    // JSON 필드 "confidence"를 Java 필드 "confidence"로 매핑
    @JsonProperty("confidence")
    private double confidence;

    // JSON 필드 "raw_response"를 Java 필드 "rawResponse"로 매핑
    // result['key']
    @JsonProperty("raw_response")
    private String rawResponse;

    // JSON 필드 "process_time"를 Java 필드 "processTime"로 매핑
    // python -> process_time = (time.time() - start_time) * 1000
    @JsonProperty("process_time")
    private double processTime;

    // JSON 필드 "fire_detected"를 Java 필드 "fireDetected"로 매핑
    // python -> result['label'] == 'fire'
    @JsonProperty("fire_detected")
    private boolean fireDetected;

    // JSON 필드 "actual_confidence"를 Java 필드 "actualConfidence"로 매핑
    // result['score']
    @JsonProperty("actual_confidence")
    private double actualConfidence;

    public double getConfidence() {
      return confidence;
    }

    public void setConfidence(double confidence) {
      log.warn("confidence: {}", confidence);
      this.confidence = confidence;
    }

    public String getRawResponse() {
      return rawResponse;
    }

    public void setRawResponse(String rawResponse) {
      log.warn("rawResponse: {}", rawResponse);
      this.rawResponse = rawResponse;
    }

    public double getProcessTime() {
      return processTime;
    }

    public void setProcessTime(double processTime) {
      log.warn("processTime: {}", processTime);
      this.processTime = processTime;
    }

    public double getActualConfidence() {
      return actualConfidence;
    }

    /*
     * 250807 : 해당 필드는 나중에는 백앤드에서 처리할 예정
     */
    public boolean isFireDetected() {
      return fireDetected;
    }
  }

  // Getters and Setters for Dataㅌㅈ
  public Data getData() {
    return data;
  }

  public void setData(Data data) {
    this.data = data;
  }
}