package com.example.apicoverageanalyzer.service;

import com.example.apicoverageanalyzer.model.CoverageResponse;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class AnalysisResultStoreService {

    private final AtomicReference<CoverageResponse> lastAnalysisResult = new AtomicReference<>();

    public void save(CoverageResponse coverageResponse) {
        lastAnalysisResult.set(coverageResponse);
    }

    public Optional<CoverageResponse> getLastAnalysisResult() {
        return Optional.ofNullable(lastAnalysisResult.get());
    }
}
