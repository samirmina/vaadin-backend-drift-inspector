package com.test.modulea;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class ModuleAApplication {
    public static void main(String[] args) {
        SpringApplication.run(ModuleAApplication.class, args);
    }
}

@Configuration
class ModuleAConfig {
    @Bean
    public ModuleAService moduleAService() {
        return new ModuleAService();
    }
}

@RestController
@RequestMapping("/api/module-a")
class ModuleAController {
    private final ModuleAService service;
    
    public ModuleAController(ModuleAService service) {
        this.service = service;
    }
    
    @GetMapping("/hello")
    public String hello() {
        return service.getMessage();
    }
}