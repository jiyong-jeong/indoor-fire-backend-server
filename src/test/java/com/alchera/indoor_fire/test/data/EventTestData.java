package com.alchera.indoor_fire.test.data;

import com.alchera.indoor_fire.database.types.Detection;
import com.alchera.indoor_fire.dto.request.external.event.InferenceLoggingDataDto;
import com.alchera.indoor_fire.dto.request.external.event.RequestCreateEventDto;

import java.util.Arrays;
import java.util.UUID;

public class EventTestData {

    public static RequestCreateEventDto createValidRequestCreateEventDto() {
        RequestCreateEventDto dto = new RequestCreateEventDto();
        dto.setCameraId(UUID.fromString("25bd5bf9-6c8e-41f2-8611-9a6179b9c4ac"));
        dto.setSendNotification(true);
        dto.setByPassInference(false);
        dto.setInferenceLoggingData(createInferenceLoggingDataDto());
        return dto;
    }

    public static RequestCreateEventDto createMinimalRequestCreateEventDto() {
        RequestCreateEventDto dto = new RequestCreateEventDto();
        dto.setCameraId(UUID.randomUUID());
        dto.setSendNotification(false);
        return dto;
    }

    public static RequestCreateEventDto createByPassInferenceDto() {
        RequestCreateEventDto dto = new RequestCreateEventDto();
        dto.setCameraId(UUID.randomUUID());
        dto.setSendNotification(true);
        dto.setByPassInference(true);
        return dto;
    }

    private static InferenceLoggingDataDto createInferenceLoggingDataDto() {
        InferenceLoggingDataDto inferenceData = new InferenceLoggingDataDto();
        
        // Detection queue related timestamps (2025-01-19 14:00:00 KST)
        inferenceData.setDetectionQueueTaskId("task-001-2025");
        inferenceData.setDetectionQueueStartTimestamp(1737262800000L);
        inferenceData.setDetectionQueueEndTimestamp(1737262801500L);
        
        // Fire and smoke detection timestamps
        inferenceData.setFireAndSmokeDetectionStartTimestamp(1737262801600L);
        inferenceData.setFireAndSmokeDetectionEndTimestamp(1737262802100L);
        
        // Anonymization timestamps
        inferenceData.setAnonymizationHumanStartTimestamp(1737262802200L);
        inferenceData.setAnonymizationHumanEndTimestamp(1737262802400L);
        inferenceData.setAnonymizationPlateStartTimestamp(1737262802500L);
        inferenceData.setAnonymizationPlateEndTimestamp(1737262802700L);
        inferenceData.setAnonymizationBlurStartTimestamp(1737262802800L);
        inferenceData.setAnonymizationBlurEndTimestamp(1737262803000L);
        
        // Event request timestamp
        inferenceData.setEventRequestStartTimestamp(1737262803100L);
        
        // Confidence scores
        inferenceData.setFireConfidenceAiBox(0.89f);
        inferenceData.setSmokeConfidenceAiBox(0.75f);
        inferenceData.setPersonConfidenceAiBox(0.92f);
        inferenceData.setPlateConfidenceAiBox(0.85f);
        
        // Image data object fields
        inferenceData.setId("img-001-2025-0119");
        inferenceData.setCameraUuid("25bd5bf9-6c8e-41f2-8611-9a6179b9c4ac");
        inferenceData.setRtspUrl("rtsp://192.0.2.100:554/stream1");
        inferenceData.setCaptureStartTimestamp(1737262799000L);
        inferenceData.setCaptureEndTimestamp(1737262799500L);
        inferenceData.setQueueStartTimestamp(1737262799600L);
        inferenceData.setQueueEndTimestamp(1737262800000L);
        inferenceData.setConsumeStartTimestamp(1737262800100L);
        inferenceData.setConsumeEndTimestamp(1737262800500L);
        inferenceData.setInferenceRequestStartTimestamp(1737262800600L);
        inferenceData.setInferenceRequestEndTimestamp(1737262801400L);
        inferenceData.setReferenceCount(1);
        inferenceData.setReleased(false);
        
        // Detection lists
        inferenceData.setFireDetections(Arrays.asList(
            createDetection(0.89f, 100.5f, 150.3f, 250.8f, 320.6f, "fire", 1, 25515.69f),
            createDetection(0.76f, 300.2f, 200.1f, 420.5f, 350.4f, "fire", 1, 18084.99f)
        ));
        
        inferenceData.setSmokeDetections(Arrays.asList(
            createDetection(0.75f, 50.0f, 80.0f, 180.0f, 200.0f, "smoke", 2, 15600.0f)
        ));
        
        inferenceData.setPersonDetections(Arrays.asList(
            createDetection(0.92f, 400.0f, 100.0f, 500.0f, 350.0f, "person", 3, 25000.0f),
            createDetection(0.88f, 520.0f, 120.0f, 620.0f, 380.0f, "person", 3, 26000.0f)
        ));
        
        inferenceData.setPlateDetections(Arrays.asList(
            createDetection(0.85f, 600.0f, 400.0f, 750.0f, 450.0f, "plate", 4, 7500.0f)
        ));
        
        return inferenceData;
    }

    private static Detection createDetection(Float confidence, Float x1, Float y1, Float x2, Float y2, 
                                            String label, Integer classId, Float area) {
        Detection detection = new Detection();
        detection.setConfidence(confidence);
        detection.setX1(x1);
        detection.setY1(y1);
        detection.setX2(x2);
        detection.setY2(y2);
        detection.setLabel(label);
        detection.setClassId(classId);
        detection.setArea(area);
        return detection;
    }

    public static RequestCreateEventDto createHighConfidenceFireEventDto() {
        RequestCreateEventDto dto = new RequestCreateEventDto();
        dto.setCameraId(UUID.randomUUID());
        dto.setSendNotification(true);
        dto.setByPassInference(false);
        
        InferenceLoggingDataDto inferenceData = new InferenceLoggingDataDto();
        inferenceData.setFireConfidenceAiBox(0.95f);
        inferenceData.setSmokeConfidenceAiBox(0.90f);
        inferenceData.setFireDetections(Arrays.asList(
            createDetection(0.95f, 0f, 0f, 100f, 100f, "fire", 1, 10000f)
        ));
        
        dto.setInferenceLoggingData(inferenceData);
        return dto;
    }

    public static RequestCreateEventDto createNoDetectionEventDto() {
        RequestCreateEventDto dto = new RequestCreateEventDto();
        dto.setCameraId(UUID.randomUUID());
        dto.setSendNotification(false);
        dto.setByPassInference(false);
        
        InferenceLoggingDataDto inferenceData = new InferenceLoggingDataDto();
        inferenceData.setFireConfidenceAiBox(0.0f);
        inferenceData.setSmokeConfidenceAiBox(0.0f);
        
        dto.setInferenceLoggingData(inferenceData);
        return dto;
    }
}