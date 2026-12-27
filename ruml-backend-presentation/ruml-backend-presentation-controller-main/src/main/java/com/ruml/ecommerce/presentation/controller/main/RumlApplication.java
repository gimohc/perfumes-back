package com.ruml.ecommerce.presentation.controller.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.ruml.ecommerce")
@EntityScan("com.ruml.ecommerce")
@EnableJpaRepositories("com.ruml.ecommerce")
@EnableScheduling
public class RumlApplication {
    public static void main(String[] args) {
        SpringApplication.run(RumlApplication.class, args);
    }
}
