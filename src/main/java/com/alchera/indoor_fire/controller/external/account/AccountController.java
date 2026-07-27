package com.alchera.indoor_fire.controller.external.account;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.database.entity.Client;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.account.ResponseGetAccountSyncDto;
import com.alchera.indoor_fire.service.device.DeviceService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.UUID;

/**
 * Backward compatibility controller for Account API
 * This controller maintains the old /accounts endpoints for frontend
 * compatibility
 * Uses DeviceService internally but presents Account interface
 */
@RestController
@RequiredArgsConstructor
@Slf4j
public class AccountController {
    private final DeviceService deviceService;

    @GetMapping("/accounts/config")
    public ResponseGetAccountSyncDto getAccountConfig(HttpServletRequest request) throws FireScoutError {
        log.info("Account sync response (backward compatibility)");

        UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
        UUID deviceId = UUID.fromString(request.getAttribute("deviceId").toString());

        log.info("Client ID: {}, Device ID (as Account ID): {}", clientId, deviceId);
        Device device = deviceService.getDeviceById(deviceId);
        Client client = device.getClient();

        if (!client.getId().equals(clientId)) {
            log.error("Client ID mismatch: clientId={}, deviceId={}", clientId, deviceId);
            throw new FireScoutError(BaseResponseEnumCode.CODE_07);
        }

        // Return legacy response format with individual fields
        return ResponseGetAccountSyncDto.fromDevice(device);
    }
}