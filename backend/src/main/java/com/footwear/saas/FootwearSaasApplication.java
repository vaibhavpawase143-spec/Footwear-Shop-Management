package com.footwear.saas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FootwearSaasApplication {

    public static void main(String[] args) {
        SpringApplication.run(FootwearSaasApplication.class, args);
    }
}

