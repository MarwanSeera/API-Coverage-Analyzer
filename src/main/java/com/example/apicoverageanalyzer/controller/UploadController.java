package com.example.apicoverageanalyzer.controller;

import com.example.apicoverageanalyzer.model.UploadResponse;
import com.example.apicoverageanalyzer.service.UploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class UploadController {

    private final UploadService uploadService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UploadResponse upload(@RequestParam("file") MultipartFile file) {
        String extractedFolderPath = uploadService.saveAndExtractZip(file);
        return new UploadResponse(extractedFolderPath);
    }
}
