package com.example.apicoverageanalyzer.controller;

import com.example.apicoverageanalyzer.model.ApiEndpoint;
import com.example.apicoverageanalyzer.model.CoverageResponse;
import com.example.apicoverageanalyzer.service.AnalysisResultStoreService;
import com.example.apicoverageanalyzer.service.CoverageService;
import com.example.apicoverageanalyzer.service.ProjectScannerService;
import com.example.apicoverageanalyzer.service.SwaggerParserService;
import com.example.apicoverageanalyzer.service.UploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class AnalyzeController {

    private final UploadService uploadService;
    private final SwaggerParserService swaggerParserService;
    private final ProjectScannerService projectScannerService;
    private final CoverageService coverageService;
    private final AnalysisResultStoreService analysisResultStoreService;

    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CoverageResponse analyze(
            @RequestParam("file") MultipartFile file,
            @RequestParam("swaggerUrl") String swaggerUrl
    ) {
        String extractedProjectPath = uploadService.saveAndExtractZip(file);

        List<ApiEndpoint> swaggerEndpoints = swaggerParserService.extractEndpoints(swaggerUrl);
        List<ApiEndpoint> projectEndpoints = projectScannerService.scanJavaFiles(extractedProjectPath);

        CoverageResponse coverageResponse = coverageService.calculateCoverage(swaggerEndpoints, projectEndpoints);
        analysisResultStoreService.save(coverageResponse);
        return coverageResponse;
    }
}
