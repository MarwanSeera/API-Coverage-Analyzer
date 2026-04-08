package com.example.apicoverageanalyzer.service;

import com.example.apicoverageanalyzer.model.ApiEndpoint;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SwaggerParserService {

    private static final Pattern HTTP_STATUS_PATTERN = Pattern.compile("HTTP response code:\\s*(\\d{3})");

    public List<ApiEndpoint> extractEndpoints(String swaggerUrl) {
        if (swaggerUrl == null || swaggerUrl.isBlank()) {
            throw new IllegalArgumentException("Query parameter 'url' is required");
        }

        ParseOptions parseOptions = new ParseOptions();
        parseOptions.setResolve(true);

        OpenAPI openAPI = null;
        List<String> candidateUrls = buildCandidateUrls(swaggerUrl);
        List<String> candidateErrors = new ArrayList<>();

        for (String candidateUrl : candidateUrls) {
            try {
                SwaggerParseResult parseResult = new OpenAPIV3Parser().readLocation(candidateUrl, null, parseOptions);
                OpenAPI candidateOpenAPI = parseResult != null ? parseResult.getOpenAPI() : null;
                if (candidateOpenAPI != null && candidateOpenAPI.getPaths() != null) {
                    openAPI = candidateOpenAPI;
                    break;
                }

                if (parseResult != null && parseResult.getMessages() != null && !parseResult.getMessages().isEmpty()) {
                    candidateErrors.add(candidateUrl + " -> " + parseResult.getMessages().get(0));
                }
            } catch (RuntimeException ex) {
                candidateErrors.add(candidateUrl + " -> " + simplifyError(ex));
            }
        }

        if (openAPI == null || openAPI.getPaths() == null) {
            throw new IllegalArgumentException(
                    "Unable to read Swagger/OpenAPI URL. "
                            + summarizeErrors(candidateErrors)
                            + " Please verify the Swagger URL and try again. Tried: "
                            + String.join(", ", candidateUrls)
            );
        }

        List<ApiEndpoint> endpoints = new ArrayList<>();

        for (Map.Entry<String, PathItem> pathEntry : openAPI.getPaths().entrySet()) {
            String path = pathEntry.getKey();
            PathItem pathItem = pathEntry.getValue();
            if (pathItem == null || pathItem.readOperationsMap() == null) {
                continue;
            }

            for (Map.Entry<PathItem.HttpMethod, Operation> operationEntry : pathItem.readOperationsMap().entrySet()) {
                PathItem.HttpMethod httpMethod = operationEntry.getKey();
                Operation operation = operationEntry.getValue();
                String operationId = resolveEndpointName(operation, httpMethod, path);
                endpoints.add(new ApiEndpoint(path, httpMethod.name(), operationId));
            }
        }

        return endpoints;
    }

    private List<String> buildCandidateUrls(String swaggerUrl) {
        String cleaned = removeQueryAndFragment(swaggerUrl.trim());
        Set<String> candidates = new LinkedHashSet<>();

        String swaggerUiBase = extractSwaggerUiBase(cleaned);
        if (swaggerUiBase != null) {
            addCommonDocCandidates(candidates, swaggerUiBase);
            addHostRootDocCandidates(candidates, cleaned);
            candidates.add(cleaned);
        } else {
            candidates.add(cleaned);
        }

        return new ArrayList<>(candidates);
    }

    private String extractSwaggerUiBase(String cleanedUrl) {
        if (cleanedUrl.contains("/webjars/swagger-ui/index.html")) {
            return cleanedUrl.substring(0, cleanedUrl.indexOf("/webjars/swagger-ui/index.html"));
        }

        if (cleanedUrl.endsWith("/webjars/swagger-ui") || cleanedUrl.endsWith("/webjars/swagger-ui/")) {
            return cleanedUrl.replaceFirst("/webjars/swagger-ui/?$", "");
        }

        if (cleanedUrl.endsWith("/webjars/swagger-ui.html")) {
            return cleanedUrl.replaceFirst("/webjars/swagger-ui\\.html$", "");
        }

        if (cleanedUrl.contains("/webjars/swagger-ui/")) {
            return cleanedUrl.substring(0, cleanedUrl.indexOf("/webjars/swagger-ui/"));
        }

        if (cleanedUrl.contains("/swagger-ui/index.html")) {
            return cleanedUrl.substring(0, cleanedUrl.indexOf("/swagger-ui/index.html"));
        }

        if (cleanedUrl.endsWith("/swagger-ui") || cleanedUrl.endsWith("/swagger-ui/")) {
            return cleanedUrl.replaceFirst("/swagger-ui/?$", "");
        }

        if (cleanedUrl.endsWith("/swagger-ui.html")) {
            return cleanedUrl.replaceFirst("/swagger-ui\\.html$", "");
        }

        if (cleanedUrl.contains("/swagger-ui/")) {
            return cleanedUrl.substring(0, cleanedUrl.indexOf("/swagger-ui/"));
        }

        return null;
    }

    private void addHostRootDocCandidates(Set<String> candidates, String url) {
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            String authority = uri.getRawAuthority();
            if (scheme == null || authority == null || authority.isBlank()) {
                return;
            }

            String root = scheme + "://" + authority;
            addCommonDocCandidates(candidates, root);
        } catch (URISyntaxException ignored) {
        }
    }

    private void addCommonDocCandidates(Set<String> candidates, String baseUrl) {
        String base = removeTrailingSlash(baseUrl);
        candidates.add(base + "/v3/api-docs");
        candidates.add(base + "/v3/api-docs.yaml");
        candidates.add(base + "/v2/api-docs");
        candidates.add(base + "/api-docs");
        candidates.add(base + "/openapi.json");
        candidates.add(base + "/api/v3/openapi.json");
    }

    private String removeTrailingSlash(String value) {
        if (value.endsWith("/") && value.length() > 1) {
            return value.substring(0, value.length() - 1);
        }
        return value;
    }

    private String removeQueryAndFragment(String url) {
        int queryIndex = url.indexOf('?');
        String noQuery = queryIndex >= 0 ? url.substring(0, queryIndex) : url;
        return removeFragment(noQuery);
    }

    private String removeFragment(String url) {
        int hashIndex = url.indexOf('#');
        if (hashIndex >= 0) {
            return url.substring(0, hashIndex);
        }
        return url;
    }

    private String summarizeErrors(List<String> candidateErrors) {
        if (candidateErrors == null || candidateErrors.isEmpty()) {
            return "No valid OpenAPI document was found.";
        }

        String prioritized = candidateErrors.stream()
                .filter(error -> error.contains("HTTP "))
                .findFirst()
            .orElse(candidateErrors.stream()
                .filter(error -> error.contains("Received HTML"))
                .findFirst()
                .orElse(candidateErrors.get(0)));

        return "Last known error: " + prioritized + ".";
    }

    private String simplifyError(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }

        String message = current.getMessage() == null ? throwable.getMessage() : current.getMessage();
        if (message == null || message.isBlank()) {
            return "Unknown error";
        }

        Matcher statusMatcher = HTTP_STATUS_PATTERN.matcher(message);
        if (statusMatcher.find()) {
            return "HTTP " + statusMatcher.group(1);
        }

        String lowerMessage = message.toLowerCase(Locale.ROOT);
        if (lowerMessage.contains("<!doctype html") || lowerMessage.contains("<html")) {
            return "Received HTML instead of OpenAPI document";
        }

        if (message.contains("timed out") || message.contains("connect timed out")) {
            return "Connection timed out";
        }

        if (message.contains("UnknownHost") || message.contains("Name or service not known")) {
            return "Host not reachable";
        }

        return message;
    }

    private String resolveEndpointName(Operation operation, PathItem.HttpMethod httpMethod, String path) {
        if (operation != null) {
            String operationId = operation.getOperationId();
            if (operationId != null && !operationId.isBlank()) {
                return operationId.trim();
            }

            String summary = operation.getSummary();
            if (summary != null && !summary.isBlank()) {
                return summary.trim();
            }
        }

        return deriveNameFromMethodAndPath(httpMethod, path);
    }

    private String deriveNameFromMethodAndPath(PathItem.HttpMethod httpMethod, String path) {
        String action = switch (httpMethod) {
            case POST -> "create";
            case PUT, PATCH -> "update";
            case DELETE -> "delete";
            default -> "get";
        };

        String cleanPath = path == null ? "" : path.trim();
        String[] segments = cleanPath.replaceAll("^/+", "").split("/");

        String resource = "endpoint";
        List<String> byParts = new ArrayList<>();

        for (String segment : segments) {
            if (segment == null || segment.isBlank()) {
                continue;
            }

            if (segment.startsWith("{") && segment.endsWith("}")) {
                String variable = segment.substring(1, segment.length() - 1);
                if (!variable.isBlank()) {
                    byParts.add(toPascalCase(variable));
                }
                continue;
            }

            resource = segment;
        }

        StringBuilder builder = new StringBuilder(action).append(toPascalCase(resource));
        if (!byParts.isEmpty()) {
            builder.append("By");
            for (String part : byParts) {
                builder.append(part);
            }
        }

        return builder.toString();
    }

    private String toPascalCase(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }

        String[] parts = raw.replaceAll("[^a-zA-Z0-9]+", " ").trim().split("\\s+");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isBlank()) {
                continue;
            }

            String lower = part.toLowerCase(Locale.ROOT);
            builder.append(Character.toUpperCase(lower.charAt(0)));
            if (lower.length() > 1) {
                builder.append(lower.substring(1));
            }
        }

        return builder.toString();
    }
}
