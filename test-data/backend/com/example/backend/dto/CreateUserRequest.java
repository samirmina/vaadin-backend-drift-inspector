package com.example.backend.dto;

import com.example.backend.enumeration.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateUserRequest {
    @NotBlank
    @Size(min = 3, max = 50)
    private String username;
    
    @NotBlank
    @Email
    private String email;
    
    @NotBlank
    @Size(min = 1, max = 100)
    private String firstName;
    
    @NotBlank
    @Size(min = 1, max = 100)
    private String lastName;
    
    // REMOVED: phoneNumber field
    // @Size(max = 20)
    // private String phoneNumber;
    
    // ADDED: non-existent field for drift testing
    private String nonExistentField;
    
    private UserRole role = UserRole.USER;
}
