package com.example.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    @Bean
    public String appName() {
        return "Test Application";
    }

    @Bean
    public AppProperties appProperties() {
        return new AppProperties();
    }
}