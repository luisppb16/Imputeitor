package com.imputar;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class ImputeitorApplication {
    public static void main(String[] args) {
        SpringApplication.run(ImputeitorApplication.class, args);
    }
}

