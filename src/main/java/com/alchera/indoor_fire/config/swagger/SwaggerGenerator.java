package com.alchera.indoor_fire.config.swagger;

import java.util.Arrays;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class SwaggerGenerator {
  @Value("${service.api.service.url}")
  private String serviceApiServiceUrl;

  @Value("${service.mode}")
  private String serviceMode;

  @Bean
  public OpenAPI openAPI() {
    SecurityScheme securityScheme = new SecurityScheme()
        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
        .in(SecurityScheme.In.HEADER).name("Authorization");

    SecurityScheme xRequestSourceSecurityScheme = new SecurityScheme()
        .type(SecurityScheme.Type.APIKEY)
        .in(SecurityScheme.In.HEADER)
        .name("X-Request-Source");

    SecurityRequirement securityRequirement = new SecurityRequirement()
        .addList("bearerAuth")
        .addList("x-request-source");

    OpenAPI api = new OpenAPI()
        .components(new Components()
            .addSecuritySchemes("bearerAuth", securityScheme)
            .addSecuritySchemes("x-request-source", xRequestSourceSecurityScheme))
        .security(Arrays.asList(securityRequirement));

    boolean isProd = "prod".equals(serviceMode);
    boolean isHttps = serviceApiServiceUrl != null && serviceApiServiceUrl.startsWith("https://");
    if (isProd && isHttps)
      api.servers(Arrays.asList(new io.swagger.v3.oas.models.servers.Server().url(serviceApiServiceUrl)));
    return api;
  }
}
