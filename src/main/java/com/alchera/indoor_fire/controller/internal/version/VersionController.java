package com.alchera.indoor_fire.controller.internal.version;

import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import com.alchera.indoor_fire.database.entity.Version;
import com.alchera.indoor_fire.database.types.ServiceTarget;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.internal.version.RequestCreateVersionDto;
import com.alchera.indoor_fire.dto.request.internal.version.RequestUpdateVersionDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.common.PageResponse;
import com.alchera.indoor_fire.dto.response.internal.version.ResponseVersionDto;
import com.alchera.indoor_fire.dto.internal.VersionCheckResultDto;
import com.alchera.indoor_fire.dto.response.internal.version.ResponseVersionCheckDto;
import com.alchera.indoor_fire.service.client.ClientService;
import com.alchera.indoor_fire.service.version.VersionCheckService;
import com.alchera.indoor_fire.service.version.VersionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/admin/versions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Version Management", description = "버전 관리 API")
public class VersionController {

  private final VersionService versionService;
  private final VersionCheckService versionCheckService;
  private final ClientService clientService;

  @PostMapping
  @Operation(summary = "버전 생성", description = """
      새로운 버전을 생성합니다.
      
      **권한:**
      - 관리자 권한 필요
      
      **필수 필드:**
      - version: 버전 문자열
      - serviceTarget: 서비스 대상 (AI_BOX, DETECTION_API_SERVICE)
      
      **선택 필드:**
      - fireThreshold: 화재 임계값 (0.00 ~ 9.99)
      - smokeThreshold: 연기 임계값 (0.00 ~ 9.99)
      - personThreshold: 사람 임계값 (0.00 ~ 9.99)
      - plateThreshold: 번호판 임계값 (0.00 ~ 9.99)
      """, responses = {
      @ApiResponse(responseCode = "200", description = "버전 생성 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청"),
      @ApiResponse(responseCode = "403", description = "권한 없음"),
      @ApiResponse(responseCode = "409", description = "이미 존재하는 버전")
  })
  public ResponseVersionDto createVersion(
      HttpServletRequest request,
      @Valid @RequestBody RequestCreateVersionDto dto,
      BindingResult bindingResult) throws FireScoutError {

    // Check admin permission
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Version version = versionService.createVersion(
        dto.getVersion(),
        dto.getServiceTarget(),
        dto.getFireThreshold(),
        dto.getSmokeThreshold(),
        dto.getPersonThreshold(),
        dto.getPlateThreshold()
    );

    return new ResponseVersionDto(version);
  }

  @PutMapping
  @Operation(summary = "버전 수정", description = """
      기존 버전 정보를 수정합니다.
      
      **권한:**
      - 관리자 권한 필요
      
      **필수 필드:**
      - id: 버전 ID
      
      **선택 필드:**
      - version: 버전 문자열
      - serviceTarget: 서비스 대상
      - 각종 threshold 값들
      """, responses = {
      @ApiResponse(responseCode = "200", description = "버전 수정 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청"),
      @ApiResponse(responseCode = "403", description = "권한 없음"),
      @ApiResponse(responseCode = "404", description = "버전을 찾을 수 없음")
  })
  public ResponseVersionDto updateVersion(
      HttpServletRequest request,
      @Valid @RequestBody RequestUpdateVersionDto dto,
      BindingResult bindingResult) throws FireScoutError {

    // Check admin permission
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    Version version = versionService.updateVersion(
        dto.getId(),
        dto.getVersion(),
        dto.getServiceTarget(),
        dto.getFireThreshold(),
        dto.getSmokeThreshold(),
        dto.getPersonThreshold(),
        dto.getPlateThreshold()
    );

    return new ResponseVersionDto(version);
  }

  @GetMapping("/{id}")
  @Operation(summary = "버전 상세 조회", description = """
      특정 버전의 상세 정보를 조회합니다.
      
      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "버전 조회 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음"),
      @ApiResponse(responseCode = "404", description = "버전을 찾을 수 없음")
  })
  public ResponseVersionDto getVersion(
      HttpServletRequest request,
      @Parameter(description = "버전 ID") @PathVariable UUID id) throws FireScoutError {

    // Check admin permission
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    Version version = versionService.getVersionById(id);
    return new ResponseVersionDto(version);
  }

  @GetMapping
  @Operation(summary = "버전 목록 조회", description = """
      버전 목록을 조회합니다.
      
      **권한:**
      - 관리자 권한 필요
      
      **필터링:**
      - serviceTarget: 특정 서비스 대상의 버전만 조회
      """, responses = {
      @ApiResponse(responseCode = "200", description = "버전 목록 조회 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음")
  })
  public PageResponse<ResponseVersionDto> getVersions(
      HttpServletRequest request,
      @Parameter(description = "서비스 대상") @RequestParam(required = false) ServiceTarget serviceTarget,
      @Parameter(description = "페이지 번호 (0부터 시작)") @RequestParam(defaultValue = "0") int page,
      @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "10") int size) throws FireScoutError {

    // Check admin permission
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    Page<Version> versionsPage;
    if (serviceTarget != null) {
      versionsPage = versionService.getVersionsByServiceTarget(serviceTarget, page, size);
    } else {
      versionsPage = versionService.getAllVersions(page, size);
    }

    Page<ResponseVersionDto> responsePage = versionsPage.map(ResponseVersionDto::new);
    return new PageResponse<>(responsePage);
  }

  @GetMapping("/latest")
  @Operation(summary = "최신 버전 조회", description = """
      특정 서비스 대상의 최신 버전을 조회합니다.
      
      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "최신 버전 조회 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음"),
      @ApiResponse(responseCode = "404", description = "버전을 찾을 수 없음")
  })
  public ResponseVersionDto getLatestVersion(
      HttpServletRequest request,
      @Parameter(description = "서비스 대상", required = true) @RequestParam ServiceTarget serviceTarget) throws FireScoutError {

    // Check admin permission
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    Version version = versionService.getLatestVersionByServiceTarget(serviceTarget);
    return new ResponseVersionDto(version);
  }

  @DeleteMapping("/{id}")
  @Operation(summary = "버전 삭제", description = """
      특정 버전을 삭제합니다.
      
      **권한:**
      - 관리자 권한 필요
      """, responses = {
      @ApiResponse(responseCode = "200", description = "버전 삭제 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음"),
      @ApiResponse(responseCode = "404", description = "버전을 찾을 수 없음")
  })
  public ResponseVersionDto deleteVersion(
      HttpServletRequest request,
      @Parameter(description = "버전 ID") @PathVariable UUID id) throws FireScoutError {

    // Check admin permission
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    Version version = versionService.getVersionById(id);
    ResponseVersionDto response = new ResponseVersionDto(version);
    versionService.deleteVersion(id);
    
    return response;
  }

  @PostMapping("/check")
  @Operation(summary = "버전 체크 실행", description = """
      모든 디바이스의 버전을 체크하고 업데이트가 필요한 디바이스를 Slack으로 알립니다.
      
      **권한:**
      - 관리자 권한 필요
      
      **동작:**
      - 모든 활성 디바이스의 AI_BOX 및 DETECTION_API_SERVICE 버전을 확인
      - 최신 버전과 비교하여 업데이트가 필요한 디바이스 식별
      - 업데이트가 필요한 디바이스가 있으면 Slack으로 알림 발송
      """, responses = {
      @ApiResponse(responseCode = "200", description = "버전 체크 실행 성공"),
      @ApiResponse(responseCode = "403", description = "권한 없음")
  })
  public ResponseVersionCheckDto checkVersions(
      HttpServletRequest request) throws FireScoutError {

    // Check admin permission
    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (!clientService.isAdminClient(clientId)) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    log.info("Manual version check triggered by client: {}", clientId);
    
    java.util.List<VersionCheckResultDto> results = versionCheckService.checkAndNotifyOutdatedVersions();
    
    ResponseVersionCheckDto response = new ResponseVersionCheckDto();
    response.setResults(results);
    response.setTotalChecked(results.size());
    response.setOutdatedCount(results.stream().filter(VersionCheckResultDto::getIsOutdated).count());
    
    return response;
  }
}