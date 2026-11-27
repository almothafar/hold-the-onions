package com.almothafar.yum.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

import java.time.InstantSource;

@SpringBootApplication
@ConfigurationPropertiesScan
public class YumControllerApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(YumControllerApiApplication.class, args);
    }

    // The time the limits on calls to Spoonacular count in, and which says when Spoonacular's day ends; their tests pass a time of their own.
    @Bean
    InstantSource instantSource() {
        return InstantSource.system();
    }
}
