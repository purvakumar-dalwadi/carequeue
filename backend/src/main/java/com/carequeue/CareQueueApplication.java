package com.carequeue;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CareQueueApplication {
    public static void main(String[] args) {
        SpringApplication.run(CareQueueApplication.class, args);
    }
}
