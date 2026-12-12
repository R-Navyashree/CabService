package com.lnt.ridedesk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// Single entry point for the application.
// @SpringBootApplication enables auto-configuration, component scanning and configuration.
@SpringBootApplication
public class RideDeskApplication {

    public static void main(String[] args) {
        SpringApplication.run(RideDeskApplication.class, args);
    }
}
