package com.example.apicoverageanalyzer.controller;

import com.example.apicoverageanalyzer.service.HealthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final HealthService healthService;

    @GetMapping("/health")
    public String health() {
        return healthService.health();
    }
}
