package com.alchera.indoor_fire.config.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.alchera.indoor_fire.interceptor.api_history.ApiHistoryInterceptor;
import com.alchera.indoor_fire.interceptor.auth.AuthInterceptor;

import org.springframework.security.web.firewall.StrictHttpFirewall;

import org.springframework.lang.NonNull;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

  @Value("${springdoc.swagger-ui.path}")
  private String swaggerUiPath;

  @Autowired
  private PermitApiList permitApiList;

  @Autowired
  private AuthInterceptor authInterceptor;

  @Autowired
  private ApiHistoryInterceptor apiHistoryInterceptor;

  @Bean
  public HttpFirewall customHttpFirewall() {
    StrictHttpFirewall firewall = new StrictHttpFirewall();
    firewall.setAllowedHeaderNames(header -> true); // 모든 헤더 이름 허용
    firewall.setAllowedHeaderValues(header -> true); // 모든 헤더 값 허용
    return firewall;
  }

  @Bean
  public WebSecurityCustomizer webSecurityCustomizer() {
    return (web) -> web.httpFirewall(customHttpFirewall());
  }

  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        .cors(cors -> cors.configure(http))
        .csrf(csrf -> csrf.disable())
        .authorizeHttpRequests(auth -> auth
            .anyRequest().permitAll());

    return http.build();
  }

  @Bean
  public WebMvcConfigurer corsConfigurer() {
    return new WebMvcConfigurer() {
      @Override
      public void addCorsMappings(@NonNull CorsRegistry registry) {
        registry.addMapping("/**")
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .allowedOriginPatterns("*")
            .allowCredentials(true)
            .exposedHeaders("Authorization", "Content-Disposition");
      }

      @SuppressWarnings("null")
      @Override
      public void addInterceptors(InterceptorRegistry registry) {

        // API History 기록 비활성화
        // registry.addInterceptor(apiHistoryInterceptor)
        //     .addPathPatterns("/**")
        //     // swagger 관련 path는 인증을 제외한다.
        //     // swaggerUiPath는 application.yml에 설정되어 있는 swagger-ui path이다.
        //     // swaggerUiPath 경로로 접근시, /api/swagger-ui/**로 redirect 되어지기 때문에
        //     // /api/swagger-ui/**도 인증을 제외한다.
        //     // /v3/api-docs/** 를 통해 swagger api를 호출 혹은 api 목록을 확인할 수 있기 때문에 인증을 제외한다.
        //     .excludePathPatterns(swaggerUiPath + "/**")
        //     .excludePathPatterns(permitApiList.getPermitApis())
        //     .excludePathPatterns("/alchera-health");

        registry.addInterceptor(authInterceptor)
            .addPathPatterns("/**")
            .excludePathPatterns(permitApiList.getPermitApis())
            .excludePathPatterns(swaggerUiPath + "/**")
            .excludePathPatterns("/login")
            .excludePathPatterns("/clients/check")
            // 관측성 엔드포인트(/actuator/prometheus·health)는 JWT 인증 대상에서 제외하고
            // 내부망/보안그룹 레벨로만 접근을 제한한다. (FSIF-1412)
            .excludePathPatterns("/actuator/**")
            .excludePathPatterns("/alchera-health");
      }
    };
  }
}