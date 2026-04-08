package com.example.apicoverageanalyzer.controller;

import com.example.apicoverageanalyzer.model.CoverageResponse;
import com.example.apicoverageanalyzer.service.AnalysisResultStoreService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
public class ExportController {

    private final AnalysisResultStoreService analysisResultStoreService;
    private final ObjectMapper objectMapper;

    @GetMapping("/export")
    public ResponseEntity<byte[]> export() {
        CoverageResponse coverageResponse = analysisResultStoreService.getLastAnalysisResult()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No analysis result available to export"));

        byte[] jsonBytes;
        try {
            jsonBytes = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(coverageResponse);
        } catch (JsonProcessingException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to serialize analysis report", ex);
        }

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"analysis-report.json\"")
                .body(jsonBytes);
    }
}
