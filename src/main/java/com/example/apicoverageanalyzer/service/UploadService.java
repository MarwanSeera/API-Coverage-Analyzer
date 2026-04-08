package com.example.apicoverageanalyzer.service;

import com.example.apicoverageanalyzer.exception.UploadProcessingException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

@Service
public class UploadService {

    private final long maxFileSizeBytes;
    private final ZipExtractionService zipExtractionService;

    public UploadService(
            @Value("${app.upload.max-file-size-bytes:52428800}") long maxFileSizeBytes,
            ZipExtractionService zipExtractionService
    ) {
        this.maxFileSizeBytes = maxFileSizeBytes;
        this.zipExtractionService = zipExtractionService;
    }

    public String saveAndExtractZip(MultipartFile file) {
        validate(file);

        try {
            Path tempZipFile = Files.createTempFile("api-coverage-upload-", ".zip");
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, tempZipFile, StandardCopyOption.REPLACE_EXISTING);
            }

            Path extractedRootDirectory = zipExtractionService.extractUploadedZip(tempZipFile);
            return extractedRootDirectory.toAbsolutePath().toString();
        } catch (IOException ex) {
            throw new UploadProcessingException("Failed to save or extract ZIP file", ex);
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("A non-empty ZIP file is required");
        }

        if (file.getSize() > maxFileSizeBytes) {
            throw new IllegalArgumentException("File size exceeds max allowed size of " + maxFileSizeBytes + " bytes");
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            throw new IllegalArgumentException("Only ZIP files are supported");
        }
    }
}
