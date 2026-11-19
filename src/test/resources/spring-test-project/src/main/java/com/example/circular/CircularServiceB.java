package com.example.circular;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class CircularServiceB {

    private final CircularServiceA serviceA;

    @Autowired
    public CircularServiceB(CircularServiceA serviceA) {
        this.serviceA = serviceA;
    }

    public String doSomethingElse() {
        return "B -> " + serviceA.doSomething();
    }
}