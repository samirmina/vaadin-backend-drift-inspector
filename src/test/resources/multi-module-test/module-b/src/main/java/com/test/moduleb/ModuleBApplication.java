package com.test.moduleb;

import com.test.modulea.ModuleAService;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class ModuleBApplication {
    public static void main(String[] args) {
        SpringApplication.run(ModuleBApplication.class, args);
    }
}

@Configuration
class ModuleBConfig {
    @Bean
    public ModuleBService moduleBService(ModuleAService moduleAService) {
        return new ModuleBService(moduleAService);
    }
}

@Service
class ModuleBService {
    private final ModuleAService moduleAService;
    
    public ModuleBService(ModuleAService moduleAService) {
        this.moduleAService = moduleAService;
    }
    
    public String getMessage() {
        return "Hello from Module B, calling: " + moduleAService.getMessage();
    }
}

@RestController
@RequestMapping("/api/module-b")
class ModuleBController {
    private final ModuleBService service;
    
    public ModuleBController(ModuleBService service) {
        this.service = service;
    }
    
    @GetMapping("/hello")
    public String hello() {
        return service.getMessage();
    }
}