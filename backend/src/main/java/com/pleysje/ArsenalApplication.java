package com.pleysje;

import com.pleysje.config.ArsenalProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(ArsenalProperties.class)
public class ArsenalApplication {

    public static void main(String[] args) {
        SpringApplication.run(ArsenalApplication.class, args);
    }
}
