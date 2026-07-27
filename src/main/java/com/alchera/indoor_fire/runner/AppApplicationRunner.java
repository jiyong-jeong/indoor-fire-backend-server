package com.alchera.indoor_fire.runner;

import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.alchera.indoor_fire.util.jwt.JwtUtil;

@Component
public class AppApplicationRunner implements ApplicationRunner {
  private final JwtUtil jwtUtil;

  public AppApplicationRunner(JwtUtil jwtTokenUtil) {
    this.jwtUtil = jwtTokenUtil;
  }

  @Override
  public void run(org.springframework.boot.ApplicationArguments args) throws Exception {
    jwtUtil.setSecret();
  }
}
