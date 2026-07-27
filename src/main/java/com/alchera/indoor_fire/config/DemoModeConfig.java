package com.alchera.indoor_fire.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import jakarta.annotation.PostConstruct;

@Configuration
@Getter
@Slf4j
public class DemoModeConfig {
    
    @Value("${demo.mode.vlm.bypass:true}")
    private boolean vlmBypass;
    
    @Value("${demo.mode.inference.bypass:true}")
    private boolean inferenceBypass;
    
    @Value("${demo.mode.anonymization.bypass:true}")
    private boolean anonymizationBypass;
    
    @Value("${demo.mode.captured.image.upload:true}")
    private boolean capturedImageUpload;
    
    @Value("${demo.mode.image.capture.interval:1}")
    private int imageCaptureInterval;
    
    @Value("${demo.mode.hitl.bypass:true}")
    private boolean hitlBypass;
    
    @PostConstruct
    public void logConfiguration() {
        log.warn("========================================");
        log.warn("Demo Mode Configuration Loaded:");
        log.warn("  VLM Bypass: {}", vlmBypass);
        log.warn("  Inference Bypass: {}", inferenceBypass);
        log.warn("  Anonymization Bypass: {}", anonymizationBypass);
        log.warn("  Captured Image Upload: {}", capturedImageUpload);
        log.warn("  Image Capture Interval: {} seconds", imageCaptureInterval);
        log.warn("  HITL Bypass: {}", hitlBypass);
        log.warn("========================================");
    }
}