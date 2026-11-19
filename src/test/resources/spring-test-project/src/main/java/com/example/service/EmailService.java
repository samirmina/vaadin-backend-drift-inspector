package com.example.service;

import org.springframework.stereotype.Service;

@Service
public class EmailService {

    public void sendWelcomeEmail(String email) {
        // Simulate sending email
        System.out.println("Sending welcome email to: " + email);
    }

    public void sendNotificationEmail(String email, String subject, String body) {
        System.out.println("Sending notification to: " + email + " - " + subject);
    }
}