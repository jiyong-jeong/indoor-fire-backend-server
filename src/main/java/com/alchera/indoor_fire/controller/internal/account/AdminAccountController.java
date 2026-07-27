package com.alchera.indoor_fire.controller.internal.account;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.alchera.indoor_fire.database.entity.Device;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.internal.account.*;
import com.alchera.indoor_fire.dto.response.internal.account.*;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.common.ResultAccountDto;
import com.alchera.indoor_fire.dto.response.common.ResultDeviceDto;
import com.alchera.indoor_fire.service.device.DeviceService;
import com.alchera.indoor_fire.service.client.ClientService;
import com.alchera.indoor_fire.util.jwt.JwtUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Backward compatibility controller for Admin Account API
 * This controller maintains the old /admin/accounts endpoints for frontend
 * compatibility
 * Uses DeviceService internally but presents Account interface
 * API structure matches AdminDeviceController for consistency
 */
@RestController
@RequestMapping("/admin/accounts")
@Slf4j
public class AdminAccountController {
    private final DeviceService deviceService;
    private final ClientService clientService;
    private final JwtUtil jwtUtil;

    public AdminAccountController(
            DeviceService deviceService,
            ClientService clientService,
            JwtUtil jwtUtil) {
        this.deviceService = deviceService;
        this.clientService = clientService;
        this.jwtUtil = jwtUtil;
    }

    @GetMapping
    @Operation(summary = "계정(디바이스) 목록 조회", description = """
            호환성을 위한 API로, 내부적으로는 DeviceService를 사용합니다.

            **주요 기능:**
            - 등록된 모든 디바이스를 Account 형태로 변환하여 반환
            - 클라이언트별 필터링 지원
            - 페이지네이션 지원

            **주의사항:**
            - 이 API는 호환성을 위해 유지되며, 새로운 개발에서는 /admin/devices 사용 권장

            **권한:**
            - 관리자 권한 필요
            """, responses = {
            @ApiResponse(responseCode = "200", description = "계정 목록 조회 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 요청"),
            @ApiResponse(responseCode = "403", description = "권한 없음")
    })
    public ResponseGetAdminAccountListDto getAccountList(
            @Valid @ParameterObject RequestGetAdminAccountListDto request,
            HttpServletRequest httpRequest,
            BindingResult bindingResult) throws FireScoutError {

        UUID clientId = UUID.fromString(httpRequest.getAttribute("clientId").toString());
        if (!clientService.isAdminClient(clientId)) {
            throw new FireScoutError(BaseResponseEnumCode.CODE_02);
        }

        if (bindingResult.hasErrors()) {
            log.error("get Account List error: {}", bindingResult.getAllErrors());
            throw new FireScoutError(BaseResponseEnumCode.CODE_01);
        }

        UUID requestClientId = request.getClientId();
        List<Device> devices = deviceService.getDeviceList(requestClientId);

        List<ResultAccountDto> resultAccountDtos = new ArrayList<>();
        for (Device device : devices) {
            ResultAccountDto resultAccountDto = new ResultAccountDto(device);
            resultAccountDtos.add(resultAccountDto);
        }

        ResponseGetAdminAccountListDto response = new ResponseGetAdminAccountListDto(resultAccountDtos, true);
        return response;
    }

    @PostMapping
    public ResponseCreateAdminAccountDto createAccount(
            @Valid @RequestBody RequestCreateAdminAccountDto request,
            HttpServletRequest httpRequest,
            BindingResult bindingResult) throws FireScoutError {

        UUID clientId = UUID.fromString(httpRequest.getAttribute("clientId").toString());
        if (!clientService.isAdminClient(clientId)) {
            throw new FireScoutError(BaseResponseEnumCode.CODE_02);
        }

        if (bindingResult.hasErrors()) {
            log.error("create Account error: {}", bindingResult.getAllErrors());
            throw new FireScoutError(BaseResponseEnumCode.CODE_01);
        }

        Device device = deviceService.createDevice(
                request.getClientId(),
                request.getName(),
                request.getDescription(),
                0.1f, 0.1f, 0.1f, 0.1f,
                true, // isActive
                false, // isCapturedImageUpload
                10, // imageCaptureInterval
                false, // isVlmBypass
                false, // isInferenceBypass
                false, // isAnonymizationBypass
                null, // accessIp
                null, // accessName
                null); // accessPassword

        ResponseCreateAdminAccountDto response = new ResponseCreateAdminAccountDto(device);
        return response;
    }

    @PostMapping("/token")
    public ResponseCreateAccountTokenDto createAccountToken(
            @Valid @RequestBody RequestCreateAdminAccountTokenDto request,
            HttpServletRequest httpRequest,
            BindingResult bindingResult) throws FireScoutError {

        UUID clientId = UUID.fromString(httpRequest.getAttribute("clientId").toString());
        if (!clientService.isAdminClient(clientId)) {
            throw new FireScoutError(BaseResponseEnumCode.CODE_02);
        }

        if (bindingResult.hasErrors()) {
            log.error("create Account Token error: {}", bindingResult.getAllErrors());
            throw new FireScoutError(BaseResponseEnumCode.CODE_01);
        }

        UUID deviceId = UUID.fromString(request.getAccountId()); // accountId maps to deviceId
        Device device = deviceService.getDeviceById(deviceId);
        if (device == null) {
            throw new FireScoutError(BaseResponseEnumCode.CODE_03);
        }

        String token = jwtUtil.generateDeviceToken(device);
        ResponseCreateAccountTokenDto response = new ResponseCreateAccountTokenDto();
        response.setToken(token);
        return response;
    }

    @PutMapping
    public ResponseUpdateAdminAccountDto updateAccount(
            @Valid @RequestBody RequestUpdateAdminAccountDto request,
            HttpServletRequest httpRequest,
            BindingResult bindingResult) throws FireScoutError {

        UUID clientId = UUID.fromString(httpRequest.getAttribute("clientId").toString());
        if (!clientService.isAdminClient(clientId)) {
            throw new FireScoutError(BaseResponseEnumCode.CODE_02);
        }

        if (bindingResult.hasErrors()) {
            log.error("update Account error: {}", bindingResult.getAllErrors());
            throw new FireScoutError(BaseResponseEnumCode.CODE_01);
        }

        Device device = deviceService.updateDevice(
                request.getAccountId(),
                request.getName(),
                request.getDescription(),
                request.getIsActive(),
                request.getIsVlmBypass(),
                request.getIsCapturedImageUpload(),
                request.getIsInferenceBypass(),
                request.getIsAnonymizationBypass(),
                request.getFireThreshold(),
                request.getSmokeThreshold(),
                request.getPersonThreshold(),
                request.getPlateThreshold(),
                null, // imageCaptureInterval
                null, // accessIp
                null, // accessName
                null, // accessPassword
                null, // deviceWorkingDirectoryPath
                null, // aiBoxVersion
                null, // aiBoxUpdatedAt
                null, // aiBoxCreatedAt
                null, // detectionApiServiceVersion
                null, // detectionApiServiceUpdatedAt
                null, // detectionApiServiceCreatedAt
                null, // createdAt
                null // connectionStatus
        );

        ResponseUpdateAdminAccountDto response = new ResponseUpdateAdminAccountDto(device);
        return response;
    }

    @DeleteMapping("/{id}")
    public ResponseUpdateAdminAccountDto deleteAccount(
            HttpServletRequest httpRequest,
            @PathVariable("id") UUID id) throws FireScoutError {

        UUID clientId = UUID.fromString(httpRequest.getAttribute("clientId").toString());
        if (!clientService.isAdminClient(clientId)) {
            throw new FireScoutError(BaseResponseEnumCode.CODE_02);
        }

        Device device = deviceService.deleteDevice(id);

        ResponseUpdateAdminAccountDto response = new ResponseUpdateAdminAccountDto(device);
        return response;
    }
}