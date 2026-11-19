package com.test.modulea;

import org.springframework.stereotype.Service;

@Service
public class ModuleAService {
    public String getMessage() {
        return "Hello from Module A";
    }
}