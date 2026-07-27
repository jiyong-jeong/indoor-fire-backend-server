package com.alchera.indoor_fire;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(exclude = { SecurityAutoConfiguration.class })
@EnableScheduling
public class IndoorFireApplication {

	public static void main(String[] args) {
		SpringApplication.run(IndoorFireApplication.class, args);
	}

}
