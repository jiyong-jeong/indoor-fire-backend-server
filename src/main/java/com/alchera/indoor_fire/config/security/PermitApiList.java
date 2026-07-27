package com.alchera.indoor_fire.config.security;

import org.springframework.stereotype.Component;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Component
public class PermitApiList {
  private String[] permitApis = {
      "/v2/api-docs",
      "/swagger-resources/**",
      "/swagger-ui.html",
      "/webjars/**",
      "/swagger-ui/**",
      "/swagger-ui.html",
      "/v3/api-docs/**",
      "/v3/api-docs",
      "/swagger-ui/**",
      "/swagger/**",
      "/swagger-ui.html",
      "/error",
      "/api/doc",
      "/error",
      "/api/swagger-ui/**",
  };

}
