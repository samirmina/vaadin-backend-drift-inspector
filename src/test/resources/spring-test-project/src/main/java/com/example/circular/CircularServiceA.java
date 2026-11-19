package com.example.circular;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class CircularServiceA {

    private final CircularServiceB serviceB;

    @Autowired
    public CircularServiceA(CircularServiceB serviceB) {
        this.serviceB = serviceB;
    }

    public String doSomething() {
        return "A -> " + serviceB.doSomethingElse();
    }
}