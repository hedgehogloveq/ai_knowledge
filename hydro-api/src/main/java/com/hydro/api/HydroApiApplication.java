package com.hydro.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication(scanBasePackages = "com.hydro")
@EnableAsync
public class HydroApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(HydroApiApplication.class, args);
    }
}
