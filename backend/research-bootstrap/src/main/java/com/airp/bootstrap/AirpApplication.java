package com.airp.bootstrap;

import com.airp.bootstrap.config.AirpProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication(scanBasePackages = "com.airp")
@MapperScan("com.airp.infrastructure.persistence.mapper")
@EnableConfigurationProperties(AirpProperties.class)
public class AirpApplication {

    public static void main(String[] args) {
        SpringApplication.run(AirpApplication.class, args);
    }
}
