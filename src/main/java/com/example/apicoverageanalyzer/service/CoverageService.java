package com.example.apicoverageanalyzer.service;

import com.example.apicoverageanalyzer.model.ApiEndpoint;
import com.example.apicoverageanalyzer.model.CoverageDetail;
import com.example.apicoverageanalyzer.model.CoverageResponse;
import com.example.apicoverageanalyzer.model.CoverageStatus;
import com.example.apicoverageanalyzer.model.CoverageSummary;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.TreeSet;

@Service
public class CoverageService {

    private final CoverageAdapterConfigService adapterConfigService;

    public CoverageService(CoverageAdapterConfigService adapterConfigService) {
        this.adapterConfigService = adapterConfigService;
    }

    public CoverageResponse calculateCoverage(List<ApiEndpoint> swaggerEndpoints, List<ApiEndpoint> projectEndpoints) {
        List<ApiEndpoint> safeSwaggerEndpoints = swaggerEndpoints == null ? List.of() : swaggerEndpoints;
        List<ApiEndpoint> safeProjectEndpoints = projectEndpoints == null ? List.of() : projectEndpoints;

        Set<String> projectPathMethodSet = new HashSet<>();
        Set<String> projectPathSet = new HashSet<>();
        Map<String, Set<String>> projectPathToMethods = new HashMap<>();

        for (ApiEndpoint endpoint : safeProjectEndpoints) {
            if (endpoint == null || endpoint.path() == null || endpoint.path().isBlank()) {
                continue;
            }

            String normalizedMethod = normalizeMethod(endpoint.method());
            Set<String> pathVariants = buildPathVariants(endpoint.path());

            for (String pathVariant : pathVariants) {
                projectPathSet.add(pathVariant);
                projectPathMethodSet.add(buildPathMethodKey(pathVariant, normalizedMethod));
                if (normalizedMethod != null) {
                    projectPathToMethods.computeIfAbsent(pathVariant, ignored -> new TreeSet<>()).add(normalizedMethod);
                }
            }
        }

        List<CoverageDetail> details = new ArrayList<>();
        Set<String> suggestionSet = new LinkedHashSet<>();
        int covered = 0;
        int partial = 0;
        int missing = 0;

        for (ApiEndpoint swaggerEndpoint : safeSwaggerEndpoints) {
            if (swaggerEndpoint == null || swaggerEndpoint.path() == null || swaggerEndpoint.path().isBlank()) {
                continue;
            }

            String originalPath = swaggerEndpoint.path();
            String originalMethod = swaggerEndpoint.method();
            String normalizedMethod = normalizeMethod(originalMethod);
            Set<String> swaggerPathVariants = buildPathVariants(originalPath);
            Set<String> matchedPathVariants = findMatchedPathVariants(swaggerPathVariants, projectPathSet);
            Set<String> matchedMethods = collectMatchedMethods(matchedPathVariants, projectPathToMethods);

            CoverageStatus status;
            String reason;
            if (matchesByPathAndMethod(swaggerPathVariants, normalizedMethod, projectPathMethodSet)) {
                status = CoverageStatus.COVERED;
                reason = "Path and HTTP method are found in project endpoints.";
                covered++;
            } else if (!matchedPathVariants.isEmpty()) {
                status = CoverageStatus.PARTIAL;
                reason = "Path is found, but HTTP method does not match. Project methods: " + String.join(", ", matchedMethods);
                partial++;
                suggestionSet.add("Test missing HTTP methods");
            } else {
                status = CoverageStatus.MISSING;
                reason = "Neither path nor HTTP method matched project endpoints.";
                missing++;
                suggestionSet.add("Add test for this endpoint");
            }

            details.add(new CoverageDetail(
                    originalPath,
                    normalizedMethod,
                    status,
                    swaggerEndpoint.operationId(),
                    reason,
                    new ArrayList<>(matchedPathVariants),
                    new ArrayList<>(matchedMethods)
            ));
        }

        CoverageSummary summary = new CoverageSummary(details.size(), covered, missing, partial);
        return new CoverageResponse(summary, details, new ArrayList<>(suggestionSet));
    }

    private boolean matchesByPathAndMethod(Set<String> pathVariants, String method, Set<String> projectPathMethodSet) {
        for (String pathVariant : pathVariants) {
            if (projectPathMethodSet.contains(buildPathMethodKey(pathVariant, method))) {
                return true;
            }
        }
        return false;
    }

    private Set<String> buildPathVariants(String path) {
        Set<String> variants = new HashSet<>();
        String normalizedPath = normalizePath(path);
        if (normalizedPath.isBlank()) {
            return variants;
        }

        variants.add(normalizedPath);

        int apiIndex = normalizedPath.indexOf("/api/");
        if (apiIndex >= 0) {
            variants.add(normalizedPath.substring(apiIndex));
        }

        int secureIndex = normalizedPath.indexOf("/secure/");
        if (secureIndex >= 0) {
            variants.add(normalizedPath.substring(secureIndex));
        } else if (normalizedPath.endsWith("/secure")) {
            variants.add("/secure");
        }

        String strippedApiServicePrefix = normalizedPath.replaceFirst("^/api/[^/]+", "");
        if (!strippedApiServicePrefix.isBlank() && strippedApiServicePrefix.startsWith("/")) {
            variants.add(strippedApiServicePrefix);
        }

        String strippedSecureServicePrefix = normalizedPath.replaceFirst("^/secure/[^/]+", "");
        if (!strippedSecureServicePrefix.isBlank() && strippedSecureServicePrefix.startsWith("/")) {
            variants.add(strippedSecureServicePrefix);
        }

        return variants;
    }

    private Set<String> findMatchedPathVariants(Set<String> swaggerPathVariants, Set<String> projectPathSet) {
        Set<String> matches = new LinkedHashSet<>();
        for (String pathVariant : swaggerPathVariants) {
            if (projectPathSet.contains(pathVariant)) {
                matches.add(pathVariant);
            }
        }
        return matches;
    }

    private Set<String> collectMatchedMethods(Set<String> matchedPathVariants, Map<String, Set<String>> projectPathToMethods) {
        if (matchedPathVariants.isEmpty()) {
            return Collections.emptySet();
        }

        Set<String> methods = new TreeSet<>();
        for (String pathVariant : matchedPathVariants) {
            methods.addAll(projectPathToMethods.getOrDefault(pathVariant, Set.of()));
        }
        return methods;
    }

    private String normalizePath(String path) {
        String trimmed = path == null ? "" : path.trim();
        String normalizedVariables = trimmed.replaceAll("\\{[^/}]+\\}", "{}");
        String normalizedSlashes = normalizedVariables.replaceAll("//+", "/");

        if (normalizedSlashes.endsWith("/") && normalizedSlashes.length() > 1) {
            return normalizedSlashes.substring(0, normalizedSlashes.length() - 1);
        }

        return normalizedSlashes;
    }

    private String normalizeMethod(String method) {
        return adapterConfigService.normalizeMethodAlias(method);
    }

    private String buildPathMethodKey(String path, String method) {
        return path + "#" + (method == null ? "" : method);
    }
}
