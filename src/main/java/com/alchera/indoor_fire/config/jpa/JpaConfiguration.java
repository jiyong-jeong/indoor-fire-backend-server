package com.alchera.indoor_fire.config.jpa;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@EnableJpaRepositories(basePackages = "com.alchera.indoor_fire.database.repository")
public class JpaConfiguration {

}
