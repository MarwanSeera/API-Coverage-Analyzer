package com.example.apicoverageanalyzer.controller;

import com.example.apicoverageanalyzer.model.CoverageDetail;
import com.example.apicoverageanalyzer.model.CoverageResponse;
import com.example.apicoverageanalyzer.model.CoverageStatus;
import com.example.apicoverageanalyzer.service.AnalysisResultStoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class DebugController {

    private final AnalysisResultStoreService analysisResultStoreService;

    @GetMapping("/debug/unmatched")
    public List<CoverageDetail> getUnmatchedEndpoints(
            @RequestParam(name = "status", defaultValue = "ALL") String status
    ) {
        CoverageResponse coverageResponse = analysisResultStoreService.getLastAnalysisResult()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No analysis result available"));

        String normalizedStatus = status.trim().toUpperCase();
        return switch (normalizedStatus) {
            case "MISSING" -> filterByStatus(coverageResponse.details(), CoverageStatus.MISSING);
            case "PARTIAL" -> filterByStatus(coverageResponse.details(), CoverageStatus.PARTIAL);
            case "ALL" -> coverageResponse.details().stream()
                    .filter(detail -> detail.status() == CoverageStatus.MISSING || detail.status() == CoverageStatus.PARTIAL)
                    .toList();
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "status must be one of: ALL, MISSING, PARTIAL");
        };
    }

    private List<CoverageDetail> filterByStatus(List<CoverageDetail> details, CoverageStatus coverageStatus) {
        return details.stream()
                .filter(detail -> detail.status() == coverageStatus)
                .toList();
    }
}
