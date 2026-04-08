package com.example.apicoverageanalyzer.service;

import com.example.apicoverageanalyzer.exception.UploadProcessingException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

@Service
public class ZipExtractionService {

    private static final List<Charset> ZIP_CHARSETS = List.of(
            StandardCharsets.UTF_8,
            Charset.forName("CP437"),
            StandardCharsets.ISO_8859_1
    );

    public Path extractUploadedZip(Path zipFilePath) {
        Path extractionBaseDirectory;
        try {
            extractionBaseDirectory = Files.createTempDirectory("api-coverage-extracted-");
            boolean hasEntries = extractToDirectory(zipFilePath, extractionBaseDirectory);
            if (!hasEntries) {
                throw new IllegalArgumentException("Invalid ZIP file: archive is empty");
            }
            return resolveRootDirectory(extractionBaseDirectory);
        } catch (ZipException ex) {
            throw new IllegalArgumentException("Invalid ZIP file", ex);
        } catch (IOException ex) {
            throw new UploadProcessingException("Failed to extract ZIP file", ex);
        }
    }

    public void cleanupExtractedDirectory(Path directory) {
        if (directory == null || Files.notExists(directory)) {
            return;
        }

        try (var walk = Files.walk(directory)) {
            walk.sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ex) {
                            throw new UploadProcessingException("Failed to cleanup extracted directory", ex);
                        }
                    });
        } catch (IOException ex) {
            throw new UploadProcessingException("Failed to cleanup extracted directory", ex);
        }
    }

    private boolean extractToDirectory(Path zipFilePath, Path destinationDirectory) throws IOException {
        IOException lastZipError = null;

        for (Charset charset : ZIP_CHARSETS) {
            try {
                clearDirectoryContents(destinationDirectory);
                return extractUsingCharset(zipFilePath, destinationDirectory, charset);
            } catch (IllegalArgumentException ex) {
                throw ex;
            } catch (ZipException ex) {
                lastZipError = ex;
            }
        }

        if (lastZipError != null) {
            throw lastZipError;
        }

        return false;
    }

    private boolean extractUsingCharset(Path zipFilePath, Path destinationDirectory, Charset charset) throws IOException {
        boolean hasEntries = false;

        try (ZipFile zipFile = new ZipFile(zipFilePath.toFile(), charset)) {
            Enumeration<? extends ZipEntry> entries = zipFile.entries();

            while (entries.hasMoreElements()) {
                ZipEntry zipEntry = entries.nextElement();
                hasEntries = true;

                Path resolvedPath = destinationDirectory.resolve(zipEntry.getName()).normalize();
                if (!resolvedPath.startsWith(destinationDirectory)) {
                    throw new IllegalArgumentException("ZIP contains invalid entry: " + zipEntry.getName());
                }

                if (zipEntry.isDirectory()) {
                    Files.createDirectories(resolvedPath);
                } else {
                    Path parent = resolvedPath.getParent();
                    if (parent != null) {
                        Files.createDirectories(parent);
                    }

                    try (InputStream inputStream = zipFile.getInputStream(zipEntry)) {
                        Files.copy(inputStream, resolvedPath, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        }

        return hasEntries;
    }

    private void clearDirectoryContents(Path directory) throws IOException {
        try (var walk = Files.walk(directory)) {
            walk.sorted(Comparator.reverseOrder())
                    .filter(path -> !path.equals(directory))
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException ex) {
                            throw new UploadProcessingException("Failed to clear extraction directory", ex);
                        }
                    });
        }
    }

    private Path resolveRootDirectory(Path extractionBaseDirectory) throws IOException {
        List<Path> topLevelEntries;
        try (var stream = Files.list(extractionBaseDirectory)) {
            topLevelEntries = stream.toList();
        }

        if (topLevelEntries.size() == 1 && Files.isDirectory(topLevelEntries.get(0))) {
            return topLevelEntries.get(0);
        }

        return extractionBaseDirectory;
    }
}