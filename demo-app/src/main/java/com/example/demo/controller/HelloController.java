package com.example.demo.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
public class HelloController {

    @GetMapping("/")
    public Map<String, Object> home() {
        return Map.of(
            "message", "Hello from Spring Boot on AWS!",
            "time", LocalDateTime.now().toString()
        );
    }

    @GetMapping("/api/Status")
    public Map<String, String> status() {
        return Map.of("status", "UP", "service", "demo-app");
    }

}
