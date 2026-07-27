package com.alchera.indoor_fire.controller.internal.user;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.validation.BindingResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.internal.user.RequestDeleteAdminUserListDto;
import com.alchera.indoor_fire.dto.request.internal.user.RequestCreateAdminTempPasswordToUserDto;
import com.alchera.indoor_fire.dto.request.internal.user.RequestCreateAdminUserDto;
import com.alchera.indoor_fire.dto.request.internal.user.RequestGetAdminUserCheckDto;
import com.alchera.indoor_fire.dto.request.internal.user.RequestGetAdminUserListDto;
import com.alchera.indoor_fire.dto.request.internal.user.RequestUpdateAdminUserDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.common.ResultGetUserDto;
import com.alchera.indoor_fire.dto.response.internal.user.ResponseCreateAdminTempPasswordToUserDto;
import com.alchera.indoor_fire.dto.response.internal.user.ResponseCreateAdminUserDto;
import com.alchera.indoor_fire.dto.response.internal.user.ResponseDeleteAdminUserDto;
import com.alchera.indoor_fire.dto.response.internal.user.ResponseDeleteAdminUserListDto;
import com.alchera.indoor_fire.dto.response.internal.user.ResponseGetAdminUserCheckDto;
import com.alchera.indoor_fire.dto.response.internal.user.ResponseGetAdminUserDto;
import com.alchera.indoor_fire.dto.response.internal.user.ResponseGetAdminUserListDto;
import com.alchera.indoor_fire.dto.response.internal.user.ResponseUpdateAdminUserDto;
import com.alchera.indoor_fire.service.client.ClientService;
import com.alchera.indoor_fire.service.mail.EmailService;
import com.alchera.indoor_fire.service.user.UserService;
import com.alchera.indoor_fire.util.password.PasswordGenerator;
import org.springframework.beans.factory.annotation.Value;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
public class AdminUserController {
  private final UserService userService;
  private final ClientService clientService;
  private final EmailService emailService;

  @Value("${email.template.path}")
  private String emailTemplatePath;

  public AdminUserController(UserService userService,
      ClientService clientService,
      PasswordGenerator passwordGenerator,
      EmailService emailService) {
    this.userService = userService;
    this.clientService = clientService;
    this.emailService = emailService;
  }

  @PostMapping("/admin/users")
  @Operation(
    summary = "사용자 생성",
    description = """
      새로운 사용자를 생성합니다.
      
      **필수 정보:**
      - clientId: 사용자가 소속될 클라이언트 ID
      - email: 사용자 이메일 (로그인 ID로 사용)
      - name: 사용자 이름
      - password: 비밀번호
      - role: 사용자 역할 (ADMIN, USER 등)
      
      **선택 정보:**
      - phoneNumber: 연락처
      - description: 설명
      
      **자동 설정:**
      - 비밀번호 암호화 처리
      - 활성 상태: true (기본값)
      - 생성 일시 자동 설정
      
      **유횤성 검사:**
      - 이메일 중복 검사
      - 클라이언트 존재 여부 확인
      
      **권한:**
      - 관리자 권한 필요
      """,
    responses = {
      @ApiResponse(responseCode = "200", description = "사용자 생성 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러, 중복 이메일)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)")
    }
  )
  public ResponseCreateAdminUserDto createUser(
      HttpServletRequest request,
      @Valid @RequestBody RequestCreateAdminUserDto requestCreateUserDto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    User user = userService.createUser(
        requestCreateUserDto.getClientId(),
        requestCreateUserDto.getLoginId(),
        requestCreateUserDto.getName(),
        requestCreateUserDto.getEmail(),
        requestCreateUserDto.getPhone(),
        requestCreateUserDto.getRole(),
        requestCreateUserDto.getDescription(),
        requestCreateUserDto.isActive());

    ResponseCreateAdminUserDto responseCreateUserDto = new ResponseCreateAdminUserDto(user);
    return responseCreateUserDto;
  }

  @PutMapping("/admin/users")
  @Operation(
    summary = "사용자 정보 수정",
    description = """
      기존 사용자의 정보를 수정합니다.
      
      **수정 가능한 정보:**
      - 이름 (name)
      - 연락처 (phoneNumber)
      - 설명 (description)
      - 활성화 상태 (isActive)
      - 사용자 역할 (role)
      
      **수정 불가능한 정보:**
      - 이메일 (email) - 로그인 ID로 사용되므로 변경 불가
      - 비밀번호 - 별도 API 사용
      
      **필수 정보:**
      - id: 수정할 사용자 ID
      
      **권한:**
      - 관리자 권한 필요
      """,
    responses = {
      @ApiResponse(responseCode = "200", description = "사용자 수정 성공"),
      @ApiResponse(responseCode = "400", description = "잘못된 요청 (CODE_01: validation 에러)"),
      @ApiResponse(responseCode = "403", description = "권한 없음 (CODE_02: 관리자 권한 필요)"),
      @ApiResponse(responseCode = "404", description = "사용자를 찾을 수 없음")
    }
  )
  public ResponseUpdateAdminUserDto updateUser(
      HttpServletRequest request,
      @Valid @RequestBody RequestUpdateAdminUserDto requestUpdateUserDto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    User user = userService.updateUser(
        requestUpdateUserDto.getId(),
        requestUpdateUserDto.getName(),
        requestUpdateUserDto.getEmail(),
        requestUpdateUserDto.getPhone(),
        requestUpdateUserDto.getRole(),
        requestUpdateUserDto.getDescription(),
        requestUpdateUserDto.getIsActive());

    ResponseUpdateAdminUserDto response = new ResponseUpdateAdminUserDto(user);
    return response;
  }

  @DeleteMapping("/admin/users/{id}")
  public ResponseDeleteAdminUserDto deleteUser(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    userService.deleteUser(id);

    ResponseDeleteAdminUserDto response = new ResponseDeleteAdminUserDto();
    response.setId(id);
    return response;
  }

  @DeleteMapping("/admin/users/batch")
  @Transactional
  public ResponseDeleteAdminUserListDto deleteUsers(
      HttpServletRequest request,
      @Valid @RequestBody RequestDeleteAdminUserListDto dto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      log.error("Validation errors: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    ResponseDeleteAdminUserListDto response = userService.deleteUsers(dto.getUserIds());

    log.info("Batch user delete completed. Success: {}, Failed: {}",
        response.getSuccessCount(), response.getFailedCount());

    return response;
  }

  @GetMapping("/admin/users")
  public ResponseGetAdminUserListDto getUser(
      HttpServletRequest request,
      @Valid @ParameterObject RequestGetAdminUserListDto dto,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    UUID requestClientId = dto.getClientId();
    Integer page = dto.getPage();
    Integer size = dto.getSize();

    Page<User> userPage = userService.getUsers(requestClientId, page, size);

    ResponseGetAdminUserListDto response = new ResponseGetAdminUserListDto();
    List<ResultGetUserDto> resultGetUserDtoList = new ArrayList<>();

    for (User user : userPage) {
      ResultGetUserDto resultGetUserDto = new ResultGetUserDto(user);
      resultGetUserDtoList.add(resultGetUserDto);
    }

    response.setUser(resultGetUserDtoList);
    response.setPage(userPage.getNumber());
    response.setSize(userPage.getSize());
    response.setTotalElements(Integer.parseInt(String.valueOf(userPage.getTotalElements())));
    response.setTotalPages(userPage.getTotalPages());

    return response;
  }

  @GetMapping("/admin/users/{id}")
  public ResponseGetAdminUserDto getUserById(
      HttpServletRequest request,
      @PathVariable("id") UUID id) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    User user = userService.getUser(id);

    ResponseGetAdminUserDto response = new ResponseGetAdminUserDto(user);
    return response;
  }

  @GetMapping("/admin/users/check")
  public ResponseGetAdminUserCheckDto getUserExistCheck(
      HttpServletRequest request,
      @Valid @ParameterObject RequestGetAdminUserCheckDto dto,
      BindingResult bindingResult) throws FireScoutError {

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    String loginId = dto.getLoginId();

    Boolean check = userService.checkUser(loginId);

    ResponseGetAdminUserCheckDto response = new ResponseGetAdminUserCheckDto();
    response.setIsExist(check);
    return response;
  }

  @PostMapping("/admin/users/temp-password")
  public ResponseCreateAdminTempPasswordToUserDto createTempPasswordToUser(
      HttpServletRequest request,
      @Valid @RequestBody RequestCreateAdminTempPasswordToUserDto dto,
      BindingResult bindingResult) throws FireScoutError {

    UUID clientId = UUID.fromString(request.getAttribute("clientId").toString());
    if (clientService.isAdminClient(clientId) == false) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_02);
    }

    if (bindingResult.hasErrors()) {
      throw new FireScoutError(BaseResponseEnumCode.CODE_01);
    }

    // String tempPassword = PasswordGenerator.generateTempPassword();
    String tempPassword = "A12345678@"; // 사용자의 혼동을 방지하기 위해 임시 비밀번호를 고정값으로 설정

    UUID userId = UUID.fromString(dto.getUserId());
    User updatedUser = userService.updateUserTempPassword(userId, tempPassword);
    String email = updatedUser.getEmail();

    String emailContent = emailService.getEmailContentFromFile(emailTemplatePath, tempPassword);

    emailService.sendEmail(email, "임시 비밀번호 발급 안내", emailContent);

    ResponseCreateAdminTempPasswordToUserDto response = new ResponseCreateAdminTempPasswordToUserDto();
    response.setUserId(userId.toString());
    response.setTempPassword(tempPassword);
    return response;
  }

}
