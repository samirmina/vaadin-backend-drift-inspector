package com.example.backend;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class UserController {
    @GetMapping("/api/users")
    @ResponseBody
    public User getUsers() {
        return new User("John", "john@example.com");
    }

    @GetMapping("/user-form")
    @ResponseBody
    public User getUserForm() {
        return new User("", "");
    }

    @PostMapping("/user-form")
    @ResponseBody
    public User saveUserForm(@RequestBody User user) {
        return user;
    }
}