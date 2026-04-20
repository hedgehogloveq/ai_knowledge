package com.hydro.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.hydro")
public class HydroApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(HydroApiApplication.class, args);
    }
}
