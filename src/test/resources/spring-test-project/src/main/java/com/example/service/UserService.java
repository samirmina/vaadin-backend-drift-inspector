package com.example.service;

import com.example.entity.User;
import com.example.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final EmailService emailService;
    private final AuditService auditService;

    @Autowired
    public UserService(UserRepository userRepository, 
                       EmailService emailService, 
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.auditService = auditService;
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User createUser(User user) {
        User saved = userRepository.save(user);
        emailService.sendWelcomeEmail(saved.getEmail());
        auditService.logUserCreation(saved.getId());
        return saved;
    }

    public User updateUser(User user) {
        User saved = userRepository.save(user);
        auditService.logUserUpdate(saved.getId());
        return saved;
    }

    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }
}