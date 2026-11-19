package com.example.service;

import org.springframework.stereotype.Service;

@Service
public class AuditService {

    public void logUserCreation(Long userId) {
        System.out.println("AUDIT: User created with ID: " + userId);
    }

    public void logUserUpdate(Long userId) {
        System.out.println("AUDIT: User updated with ID: " + userId);
    }

    public void logUserDeletion(Long userId) {
        System.out.println("AUDIT: User deleted with ID: " + userId);
    }
}