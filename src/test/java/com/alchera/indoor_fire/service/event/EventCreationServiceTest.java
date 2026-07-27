package com.alchera.indoor_fire.service.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alchera.indoor_fire.database.entity.Camera;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.InferenceLog;
import com.alchera.indoor_fire.dto.request.external.event.RequestCreateEventDto;
import com.alchera.indoor_fire.dto.response.external.inferenece.InferenceResponse;
import com.alchera.indoor_fire.test.data.EventTestData;

/**
 * createInferenceLog 의 inference_request_* timestamp 기록 검증.
 *
 * 과거 구현은 setInferenceTimestamps 가 start/end 를 연속 now() 로 찍어 추론 왕복 시간을
 * 측정하지 못했다. 현재는 호출 측이 performInference 직전/직후 실측값을 넘겨 기록한다.
 * - 측정값이 주어지면 AI-Box logData 값보다 우선해 덮어쓴다.
 * - 측정값이 null(추론 미수행 경로)이면 logData 값을 보존한다.
 */
class EventCreationServiceTest {

  // createInferenceLog 는 주입 서비스들을 사용하지 않으므로 전부 null 로 생성한다.
  private final EventCreationService service =
      new EventCreationService(null, null, null, null, null, null, null, null, null, null, null, null, null);

  private InferenceLog invokeCreateInferenceLog(RequestCreateEventDto dto, Camera camera,
      Long start, Long end) throws Exception {
    Method method = EventCreationService.class.getDeclaredMethod(
        "createInferenceLog",
        RequestCreateEventDto.class, InferenceResponse.class, Camera.class, Long.class, Long.class);
    method.setAccessible(true);
    return (InferenceLog) method.invoke(service, dto, null, camera, start, end);
  }

  private Camera mockCamera() {
    Client client = mock(Client.class);
    lenient().when(client.getIsCommissioningMode()).thenReturn(false);
    Device device = mock(Device.class);
    lenient().when(device.getClient()).thenReturn(client);
    Camera camera = mock(Camera.class);
    lenient().when(camera.getDevice()).thenReturn(device);
    lenient().when(camera.getEventThreshold()).thenReturn(0.1);
    return camera;
  }

  @Test
  @DisplayName("실측 추론 호출 시각이 주어지면 inference_request_* 에 그대로 기록되고 logData 값을 덮어쓴다")
  void recordsMeasuredInferenceRoundTrip() throws Exception {
    RequestCreateEventDto dto = EventTestData.createValidRequestCreateEventDto();
    long start = 1_700_000_000_000L;
    long end = start + 7_523L; // 7.5초 왕복

    InferenceLog log = invokeCreateInferenceLog(dto, mockCamera(), start, end);

    assertEquals(start, log.getInferenceRequestStartTimestamp());
    assertEquals(end, log.getInferenceRequestEndTimestamp());
    // 왕복 시간이 음수가 아니고 측정값과 일치해야 한다.
    assertEquals(7_523L,
        log.getInferenceRequestEndTimestamp() - log.getInferenceRequestStartTimestamp());
  }

  @Test
  @DisplayName("추론 미수행 경로(측정값 null)에서는 AI-Box logData 의 inference_request_* 를 보존한다")
  void preservesLogDataWhenNotMeasured() throws Exception {
    RequestCreateEventDto dto = EventTestData.createValidRequestCreateEventDto();
    // EventTestData 의 logData 가 채운 값 (덮어쓰지 않아야 함)
    Long logDataStart = dto.getInferenceLoggingData().getInferenceRequestStartTimestamp();
    Long logDataEnd = dto.getInferenceLoggingData().getInferenceRequestEndTimestamp();

    InferenceLog log = invokeCreateInferenceLog(dto, mockCamera(), null, null);

    assertEquals(logDataStart, log.getInferenceRequestStartTimestamp());
    assertEquals(logDataEnd, log.getInferenceRequestEndTimestamp());
  }

  @Test
  @DisplayName("getImageDimensions: 유효한 이미지는 헤더에서 실제 폭·높이를 읽는다 (전체 디코딩 없이)")
  void getImageDimensions_readsActualSizeFromHeader() throws Exception {
    byte[] png = pngBytes(320, 200);

    int[] dims = invokeGetImageDimensions(png);

    assertEquals(320, dims[0]);
    assertEquals(200, dims[1]);
  }

  @Test
  @DisplayName("getImageDimensions: 손상/비이미지 데이터는 기본값(1920x1080)을 반환한다")
  void getImageDimensions_fallbackOnInvalidData() throws Exception {
    int[] dims = invokeGetImageDimensions(new byte[] { 0x1, 0x2, 0x3, 0x4 });

    assertEquals(1920, dims[0]);
    assertEquals(1080, dims[1]);
  }

  private int[] invokeGetImageDimensions(byte[] imageData) throws Exception {
    Method method = EventCreationService.class.getDeclaredMethod("getImageDimensions", byte[].class);
    method.setAccessible(true);
    return (int[]) method.invoke(service, (Object) imageData);
  }

  private byte[] pngBytes(int width, int height) throws Exception {
    BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    ImageIO.write(img, "png", baos);
    return baos.toByteArray();
  }
}
