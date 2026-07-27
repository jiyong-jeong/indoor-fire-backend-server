package com.alchera.indoor_fire.controller.external.login;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.alchera.indoor_fire.database.entity.Session;
import com.alchera.indoor_fire.database.entity.User;
import com.alchera.indoor_fire.dto.error.FireScoutError;
import com.alchera.indoor_fire.dto.request.external.login.RequestLoginDto;
import com.alchera.indoor_fire.dto.response.common.BaseResponseEnumCode;
import com.alchera.indoor_fire.dto.response.external.login.ResponseLoginDto;
import com.alchera.indoor_fire.service.session.SessionService;
import com.alchera.indoor_fire.service.user.UserService;
import com.alchera.indoor_fire.util.jwt.JwtUtil;
import com.alchera.indoor_fire.util.request_source.RequestSourceUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@Slf4j
public class LoginController {

  private final UserService userService;
  private final SessionService sessionService;
  private final JwtUtil jwtUtil;

  public LoginController(UserService userService, SessionService sessionService, JwtUtil jwtUtil) {
    this.userService = userService;
    this.sessionService = sessionService;
    this.jwtUtil = jwtUtil;
  }

  @PostMapping("/login")
  public ResponseLoginDto login(
      @Valid @RequestBody RequestLoginDto dto,
      BindingResult bindingResult) throws FireScoutError {
    HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes())
        .getRequest();

    RequestSourceUtil.generateRequestSource(request);

    if (bindingResult.hasErrors()) {
      log.error("login error: {}", bindingResult.getAllErrors());
      throw new FireScoutError(BaseResponseEnumCode.CODE_04);
    }

    User user = userService.validateUser(dto.getClientName(), dto.getLoginId(), dto.getPassword());

    Session session = sessionService.createSession(user, request);
    String token = jwtUtil.generateToken(session);
    session.setJwtToken(token);
    sessionService.updateSession(session);

    ResponseLoginDto responseLoginDto = new ResponseLoginDto();
    responseLoginDto.setToken(token);
    return responseLoginDto;
  }
}
