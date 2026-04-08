package com.example.apicoverageanalyzer.service;

import org.springframework.stereotype.Service;

@Service
public class HealthService {

    public String health() {
        return "OK";
    }
}
