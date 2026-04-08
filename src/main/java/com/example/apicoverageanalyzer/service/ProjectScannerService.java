package com.example.apicoverageanalyzer.service;

import com.example.apicoverageanalyzer.model.ApiEndpoint;
import com.example.apicoverageanalyzer.exception.UploadProcessingException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ProjectScannerService {

    private static final Pattern QUOTED_PATH_PATTERN = Pattern.compile("\"(https?://[^\"\\s]+|/[^\"\\s]*)\"");
    private static final Pattern CLIENT_METHOD_PATTERN = Pattern.compile("\\.(get|post|put|delete|patch|head|options|trace)\\s*\\(\\s*\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern HELPER_METHOD_PATTERN = Pattern.compile("make(Get|Post|Put|Delete|Patch|Head|Options|Trace)Call\\s*\\(\\s*request\\(([^,\\)]+)", Pattern.CASE_INSENSITIVE);
        private static final Pattern HELPER_METHOD_MULTILINE_PATTERN = Pattern.compile(
            "make(Get|Post|Put|Delete|Patch|Head|Options|Trace)Call\\s*\\([\\s\\S]{0,200}?request\\s*\\(\\s*([^,\\)]+)",
            Pattern.CASE_INSENSITIVE
        );
    private static final Pattern STRING_CONSTANT_PATTERN = Pattern.compile("\\bString\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*\"([^\"]*?/[^\"]*)\"");
    private static final Pattern ENUM_PATH_CONSTANT_PATTERN = Pattern.compile("\\b([A-Z][A-Z0-9_]*)\\s*\\(\\s*\"([^\"]*?/[^\"]*)\"");
    private static final Pattern STRING_FORMAT_PATTERN = Pattern.compile("String\\.format\\s*\\(\\s*([A-Z][A-Z0-9_]*|[A-Za-z0-9_$.]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANNOTATION_METHOD_PATH_PATTERN = Pattern.compile("@(GetMapping|PostMapping|PutMapping|DeleteMapping|PatchMapping)\\s*\\(([^)]*)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern REQUEST_MAPPING_PATTERN = Pattern.compile("@RequestMapping\\s*\\(([^)]*)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern METHOD_IN_REQUEST_MAPPING_PATTERN = Pattern.compile("RequestMethod\\.(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|TRACE)", Pattern.CASE_INSENSITIVE);
        private static final Pattern EXCHANGE_CALL_WITH_METHOD_PATTERN = Pattern.compile(
            "\\.exchange\\s*\\(\\s*([^,\\)]+)\\s*,[\\s\\S]*?HttpMethod\\.(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|TRACE)",
            Pattern.CASE_INSENSITIVE
        );
        private static final Pattern FLUENT_METHOD_URI_PATTERN = Pattern.compile(
            "\\.(get|post|put|delete|patch|head|options|trace)\\s*\\(\\s*\\)[\\s\\S]{0,600}?\\.uri\\s*\\(\\s*([^,\\)]+)",
            Pattern.CASE_INSENSITIVE
        );
        private static final Pattern METHOD_HTTP_METHOD_URI_PATTERN = Pattern.compile(
            "\\.method\\s*\\(\\s*HttpMethod\\.(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|TRACE)\\s*\\)[\\s\\S]{0,600}?\\.uri\\s*\\(\\s*([^,\\)]+)",
            Pattern.CASE_INSENSITIVE
        );
            private static final Pattern SEND_REQUEST_METHOD_PATTERN = Pattern.compile(
                "\\bsend(Get|Post|Put|Delete|Patch|Head|Options|Trace)Request\\s*\\(",
                Pattern.CASE_INSENSITIVE
            );
                private static final Pattern SEND_REQUEST_CALL_PATTERN = Pattern.compile(
                    "\\bsend(Get|Post|Put|Delete|Patch|Head|Options|Trace)Request(WithExtendUrl|WithExtendURL)?\\s*\\(([^;]*)\\)",
                    Pattern.CASE_INSENSITIVE
                );
            private static final Pattern GET_API_URL_METHOD_PATTERN = Pattern.compile("\\bgetApiUrl\\s*\\(");
                private static final Pattern CONFIG_PROPERTY_KEY_PATTERN = Pattern.compile("getProperty\\s*\\(\\s*\"([^\"]+)\"\\s*\\)");
                private static final Pattern CONFIG_ACCESSOR_METHOD_PATTERN = Pattern.compile(
                    "\\b(?:public|protected|private)?\\s*(?:static\\s+)?String\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*\\([^)]*\\)\\s*\\{\\s*return\\s+[A-Za-z0-9_$.()\\s]+?\\bget(?:Global|Env)?Property\\s*\\(\\s*\"([^\"]+)\"\\s*\\)\\s*;\\s*\\}",
                    Pattern.CASE_INSENSITIVE
                );
                private static final Pattern SIMPLE_STRING_RETURN_METHOD_PATTERN = Pattern.compile(
                    "\\b(?:public|protected|private)?\\s*(?:static\\s+)?String\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*\\([^)]*\\)\\s*\\{[\\s\\S]{0,500}?\\breturn\\s+([^;]+);",
                    Pattern.CASE_INSENSITIVE
                );
                private static final Pattern STRING_ASSIGNMENT_PATTERN = Pattern.compile(
                    "\\bString\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*([^;]+);",
                    Pattern.CASE_INSENSITIVE
                );
                private static final Pattern REQUEST_SPEC_BASE_PATH_PATTERN = Pattern.compile(
                    "RequestSpecification\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*[\\s\\S]{0,2400}?\\.setBasePath\\s*\\(\\s*([\\s\\S]{1,260}?)\\s*\\)[\\s\\S]{0,2400}?;",
                    Pattern.CASE_INSENSITIVE
                );
                private static final Pattern REQUEST_SPEC_SET_BASE_PATH_PATTERN = Pattern.compile(
                    "\\b([A-Za-z_][A-Za-z0-9_]*)\\s*\\.\\s*setBasePath\\s*\\(\\s*([^)]+?)\\s*\\)",
                    Pattern.CASE_INSENSITIVE
                );
                private static final Pattern REQUEST_SPEC_CALL_METHOD_PATTERN = Pattern.compile(
                    "\\b([A-Za-z_][A-Za-z0-9_]*)\\s*\\.\\s*(get|post|put|delete|patch|head|options|trace)\\s*\\(\\s*([A-Za-z_][A-Za-z0-9_]*)\\b[^)]*\\)",
                    Pattern.CASE_INSENSITIVE
                );
                private static final Pattern KEY_VALUE_LINE_PATTERN = Pattern.compile("^\\s*([A-Za-z0-9_.-]+)\\s*[:=]\\s*(.+?)\\s*$");

    public List<ApiEndpoint> scanJavaFiles(String rootDirectoryPath) {
        if (rootDirectoryPath == null || rootDirectoryPath.isBlank()) {
            throw new IllegalArgumentException("Root directory path is required");
        }

        Path rootDirectory = Path.of(rootDirectoryPath);
        if (!Files.exists(rootDirectory) || !Files.isDirectory(rootDirectory)) {
            throw new IllegalArgumentException("Root directory does not exist: " + rootDirectoryPath);
        }

        Set<ApiEndpoint> endpoints = new LinkedHashSet<>();
        Map<String, Set<String>> pathConstants = new HashMap<>();
        Map<String, Set<String>> configPathHints = collectConfigPathHints(rootDirectory);
        Map<String, Set<String>> configAccessorPathHints = collectConfigAccessorPathHints(rootDirectory, configPathHints);

        try (var pathStream = Files.walk(rootDirectory)) {
            List<Path> javaFiles = pathStream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> !isMacMetadataPath(path))
                    .toList();

            for (Path javaFile : javaFiles) {
                collectPathConstants(javaFile, pathConstants);
            }

            for (Path javaFile : javaFiles) {
                extractEndpointsFromFile(javaFile, endpoints, pathConstants, configPathHints, configAccessorPathHints);
            }
        } catch (IOException ex) {
            throw new UploadProcessingException("Failed to scan Java files", ex);
        }

        return new ArrayList<>(endpoints);
    }

    private void extractEndpointsFromFile(
            Path javaFile,
            Set<ApiEndpoint> endpoints,
            Map<String, Set<String>> pathConstants,
                Map<String, Set<String>> configPathHints,
                Map<String, Set<String>> configAccessorPathHints
    ) {
        List<String> lines;
        try {
            lines = Files.readAllLines(javaFile);
        } catch (IOException ex) {
            return;
        }

        String fileContent = String.join("\n", lines);
        Map<String, Set<String>> filePathConstants = copyPathConstants(pathConstants);
        Map<String, String> methodPathTemplates = collectSimplePathMethodTemplates(fileContent, filePathConstants);
        Map<String, String> variablePathTemplates = collectStringVariablePathTemplates(fileContent, filePathConstants, methodPathTemplates);
        for (Map.Entry<String, String> variableTemplate : variablePathTemplates.entrySet()) {
            filePathConstants.computeIfAbsent(variableTemplate.getKey(), ignored -> new LinkedHashSet<>())
                .add(variableTemplate.getValue());
        }
        List<String> apiUrlPaths = extractApiUrlPaths(lines, configPathHints, configAccessorPathHints);
        extractFromSendRequestMethods(fileContent, apiUrlPaths, endpoints, filePathConstants, methodPathTemplates);
        extractFromRequestSpecificationCalls(fileContent, endpoints, filePathConstants, methodPathTemplates);
        extractFromHelperMethodCallMultiline(fileContent, endpoints, filePathConstants);
        extractFromExchangeCall(fileContent, endpoints, filePathConstants);
        extractFromFluentUriCalls(fileContent, endpoints, filePathConstants);

        for (String line : lines) {
            extractFromClientMethodCall(line, endpoints);
            extractFromHelperMethodCall(line, endpoints, filePathConstants);
            extractFromAnnotation(line, endpoints);
            extractFromRequestMapping(line, endpoints);
            extractFromQuotedPaths(line, endpoints);
        }
    }

    private void extractFromSendRequestMethods(
            String fileContent,
            List<String> apiUrlPaths,
            Set<ApiEndpoint> endpoints,
            Map<String, Set<String>> pathConstants,
            Map<String, String> methodPathTemplates
    ) {
        if (apiUrlPaths.isEmpty()) {
            return;
        }

        Matcher callMatcher = SEND_REQUEST_CALL_PATTERN.matcher(fileContent);
        while (callMatcher.find()) {
            String method = callMatcher.group(1).toUpperCase(Locale.ROOT);
            boolean isExtendedUrlCall = callMatcher.group(2) != null;
            String callArguments = callMatcher.group(3);
            String trailingPathTemplate = isExtendedUrlCall
                    ? buildExtendedPathTemplate(callArguments, pathConstants, methodPathTemplates)
                    : buildTrailingPathTemplate(callArguments, pathConstants, methodPathTemplates);

            for (String path : apiUrlPaths) {
                String resolvedPath = combinePaths(path, trailingPathTemplate);
                if (isValidEndpointPath(resolvedPath)) {
                    endpoints.add(new ApiEndpoint(resolvedPath, method));
                }
            }
        }

        Matcher matcher = SEND_REQUEST_METHOD_PATTERN.matcher(fileContent);
        while (matcher.find()) {
            String method = matcher.group(1).toUpperCase(Locale.ROOT);
            for (String path : apiUrlPaths) {
                if (isValidEndpointPath(path)) {
                    endpoints.add(new ApiEndpoint(path, method));
                }
            }
        }
    }

    private void extractFromRequestSpecificationCalls(
            String fileContent,
            Set<ApiEndpoint> endpoints,
            Map<String, Set<String>> pathConstants,
            Map<String, String> methodPathTemplates
    ) {
        Map<String, String> requestVariablePath = new HashMap<>();

        Matcher basePathMatcher = REQUEST_SPEC_BASE_PATH_PATTERN.matcher(fileContent);
        while (basePathMatcher.find()) {
            String requestVarName = basePathMatcher.group(1).trim();
            String basePathExpression = basePathMatcher.group(2).trim();
            String resolvedPath = inferPathFragment(basePathExpression, pathConstants, methodPathTemplates);
            if (!resolvedPath.isBlank()) {
                requestVariablePath.put(requestVarName, resolvedPath);
            }
        }

        Matcher setBasePathMatcher = REQUEST_SPEC_SET_BASE_PATH_PATTERN.matcher(fileContent);
        while (setBasePathMatcher.find()) {
            String requestVarName = setBasePathMatcher.group(1).trim();
            String basePathExpression = setBasePathMatcher.group(2).trim();
            String resolvedPath = inferPathFragment(basePathExpression, pathConstants, methodPathTemplates);
            if (!resolvedPath.isBlank()) {
                requestVariablePath.put(requestVarName, resolvedPath);
            }
        }

        Matcher callMethodMatcher = REQUEST_SPEC_CALL_METHOD_PATTERN.matcher(fileContent);
        while (callMethodMatcher.find()) {
            String method = callMethodMatcher.group(2).toUpperCase(Locale.ROOT);
            String requestVarName = callMethodMatcher.group(3).trim();
            String resolvedPath = resolveNearestRequestPathBeforeCall(
                    fileContent,
                    requestVarName,
                    callMethodMatcher.start(),
                    pathConstants,
                    methodPathTemplates
            );
            if (resolvedPath.isBlank()) {
                resolvedPath = requestVariablePath.getOrDefault(requestVarName, "");
            }
            if (isValidEndpointPath(resolvedPath)) {
                endpoints.add(new ApiEndpoint(resolvedPath, method));
            }
        }
    }

    private String resolveNearestRequestPathBeforeCall(
            String fileContent,
            String requestVarName,
            int callStartIndex,
            Map<String, Set<String>> pathConstants,
            Map<String, String> methodPathTemplates
    ) {
        if (requestVarName == null || requestVarName.isBlank() || callStartIndex <= 0) {
            return "";
        }

        String prefix = fileContent.substring(0, callStartIndex);
        String escapedRequestVar = Pattern.quote(requestVarName.trim());

        Pattern directSetBasePathPattern = Pattern.compile(
                "\\b" + escapedRequestVar + "\\s*\\.\\s*setBasePath\\s*\\(\\s*([^)]+?)\\s*\\)",
                Pattern.CASE_INSENSITIVE
        );
        String directExpression = getLastCapturedGroup(prefix, directSetBasePathPattern, 1);
        if (!directExpression.isBlank()) {
            String resolved = inferPathFragment(directExpression, pathConstants, methodPathTemplates);
            if (!resolved.isBlank()) {
                return resolved;
            }
        }

        Pattern chainedSetBasePathPattern = Pattern.compile(
                "RequestSpecification\\s+" + escapedRequestVar + "\\s*=\\s*[\\s\\S]{0,2400}?\\.setBasePath\\s*\\(\\s*([\\s\\S]{1,260}?)\\s*\\)[\\s\\S]{0,2400}?;",
                Pattern.CASE_INSENSITIVE
        );
        String chainedExpression = getLastCapturedGroup(prefix, chainedSetBasePathPattern, 1);
        if (!chainedExpression.isBlank()) {
            return inferPathFragment(chainedExpression, pathConstants, methodPathTemplates);
        }

        return "";
    }

    private String getLastCapturedGroup(String content, Pattern pattern, int groupIndex) {
        Matcher matcher = pattern.matcher(content);
        String lastValue = "";
        while (matcher.find()) {
            String candidate = matcher.group(groupIndex);
            if (candidate != null && !candidate.isBlank()) {
                lastValue = candidate.trim();
            }
        }
        return lastValue;
    }

        private List<String> extractApiUrlPaths(
            List<String> lines,
            Map<String, Set<String>> configPathHints,
            Map<String, Set<String>> configAccessorPathHints
        ) {
        Set<String> suffixPaths = new LinkedHashSet<>();
        Set<String> basePrefixPaths = new LinkedHashSet<>();
        Set<String> resolvedPaths = new LinkedHashSet<>();
        boolean insideGetApiUrl = false;
        int methodBraceDepth = 0;

        for (String line : lines) {
            String trimmed = line.trim();

            if (!insideGetApiUrl && GET_API_URL_METHOD_PATTERN.matcher(trimmed).find()) {
                insideGetApiUrl = true;
            }

            if (!insideGetApiUrl) {
                continue;
            }

            methodBraceDepth += countChar(trimmed, '{');
            methodBraceDepth -= countChar(trimmed, '}');

            Matcher pathMatcher = QUOTED_PATH_PATTERN.matcher(trimmed);
            while (pathMatcher.find()) {
                String normalizedPath = normalizePathLikeTemplate(pathMatcher.group(1));
                if (isValidEndpointPath(normalizedPath)) {
                    suffixPaths.add(normalizedPath);
                }
            }

            Matcher propertyKeyMatcher = CONFIG_PROPERTY_KEY_PATTERN.matcher(trimmed);
            while (propertyKeyMatcher.find()) {
                String key = propertyKeyMatcher.group(1).trim();
                basePrefixPaths.addAll(configPathHints.getOrDefault(key, Set.of()));
            }

            for (Map.Entry<String, Set<String>> accessorHint : configAccessorPathHints.entrySet()) {
                String accessorName = accessorHint.getKey();
                if (trimmed.matches(".*\\b" + Pattern.quote(accessorName) + "\\s*\\(.*")) {
                    basePrefixPaths.addAll(accessorHint.getValue());
                }
            }

            if (methodBraceDepth <= 0 && trimmed.contains("}")) {
                insideGetApiUrl = false;
                methodBraceDepth = 0;
            }
        }

        if (basePrefixPaths.isEmpty()) {
            resolvedPaths.addAll(suffixPaths);
        } else if (suffixPaths.isEmpty()) {
            resolvedPaths.addAll(basePrefixPaths);
        } else {
            for (String basePath : basePrefixPaths) {
                for (String suffixPath : suffixPaths) {
                    String combinedPath = combinePaths(basePath, suffixPath);
                    if (isValidEndpointPath(combinedPath)) {
                        resolvedPaths.add(combinedPath);
                    }
                }
            }
            resolvedPaths.addAll(suffixPaths);
        }

        return new ArrayList<>(resolvedPaths);
    }

    private Map<String, Set<String>> collectConfigAccessorPathHints(
            Path rootDirectory,
            Map<String, Set<String>> configPathHints
    ) {
        Map<String, Set<String>> accessorHints = new HashMap<>();

        if (configPathHints.isEmpty()) {
            return accessorHints;
        }

        try (var pathStream = Files.walk(rootDirectory)) {
            List<Path> javaFiles = pathStream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> !isMacMetadataPath(path))
                    .toList();

            for (Path javaFile : javaFiles) {
                String fileContent;
                try {
                    fileContent = Files.readString(javaFile);
                } catch (IOException ex) {
                    continue;
                }

                Matcher accessorMatcher = CONFIG_ACCESSOR_METHOD_PATTERN.matcher(fileContent);
                while (accessorMatcher.find()) {
                    String accessorName = accessorMatcher.group(1).trim();
                    String key = accessorMatcher.group(2).trim();
                    Set<String> hints = configPathHints.getOrDefault(key, Set.of());
                    if (hints.isEmpty()) {
                        continue;
                    }

                    accessorHints.computeIfAbsent(accessorName, ignored -> new LinkedHashSet<>())
                            .addAll(hints);
                }
            }
        } catch (IOException ex) {
            return accessorHints;
        }

        return accessorHints;
    }

        private String buildTrailingPathTemplate(
            String callArguments,
            Map<String, Set<String>> pathConstants,
            Map<String, String> methodPathTemplates
        ) {
        List<String> arguments = splitArguments(callArguments);
        if (arguments.size() <= 2) {
            return "";
        }

        StringBuilder trailingPath = new StringBuilder();
        for (int index = 2; index < arguments.size(); index++) {
            String fragment = inferPathFragment(arguments.get(index), pathConstants, methodPathTemplates);
            if (fragment.isBlank()) {
                continue;
            }

            if (trailingPath.isEmpty()) {
                trailingPath.append(fragment);
            } else {
                trailingPath.append(fragment.startsWith("/") ? fragment : "/" + fragment);
            }
        }

        String normalized = normalizePathLikeTemplate(trailingPath.toString());
        return normalized == null ? "" : normalized;
    }

        private String buildExtendedPathTemplate(
            String callArguments,
            Map<String, Set<String>> pathConstants,
            Map<String, String> methodPathTemplates
        ) {
        List<String> arguments = splitArguments(callArguments);
        if (arguments.isEmpty()) {
            return "";
        }

        for (int index = arguments.size() - 1; index >= 0; index--) {
            String fragment = inferPathFragment(arguments.get(index), pathConstants, methodPathTemplates);
            if (!fragment.isBlank()) {
                return fragment;
            }
        }

        return "";
    }

        private String inferPathFragment(
            String expression,
            Map<String, Set<String>> pathConstants,
            Map<String, String> methodPathTemplates
        ) {
        if (expression == null) {
            return "";
        }

        String trimmed = expression.trim();
        if (trimmed.isBlank() || "null".equalsIgnoreCase(trimmed)) {
            return "";
        }

        List<String> resolved = resolvePathExpressions(trimmed, pathConstants);
        if (!resolved.isEmpty()) {
            return resolved.get(0);
        }

        String methodTemplatePath = resolvePathFromMethodCall(trimmed, methodPathTemplates);
        if (!methodTemplatePath.isBlank()) {
            return methodTemplatePath;
        }

        if (isSimpleQuotedLiteral(trimmed)) {
            String literal = trimmed.substring(1, trimmed.length() - 1);
            String normalizedLiteral = normalizePathLikeTemplate(literal.startsWith("/") ? literal : "/" + literal);
            return normalizedLiteral == null ? "" : normalizedLiteral;
        }

        if (trimmed.contains("+")) {
            return inferConcatenatedPath(trimmed, pathConstants, methodPathTemplates);
        }

        return looksLikePathVariable(trimmed) ? "/{}" : "";
    }

        private String inferConcatenatedPath(
            String expression,
            Map<String, Set<String>> pathConstants,
            Map<String, String> methodPathTemplates
        ) {
        List<String> parts = splitByPlus(expression);
        if (parts.isEmpty()) {
            return "";
        }

        StringBuilder candidate = new StringBuilder();
        for (String part : parts) {
            String trimmedPart = part.trim();
            if (trimmedPart.isBlank() || "null".equalsIgnoreCase(trimmedPart)) {
                continue;
            }

            if (trimmedPart.startsWith("\"") && trimmedPart.endsWith("\"") && trimmedPart.length() >= 2) {
                candidate.append(trimmedPart, 1, trimmedPart.length() - 1);
                continue;
            }

            List<String> resolvedPart = resolvePathExpressions(trimmedPart, pathConstants);
            if (!resolvedPart.isEmpty()) {
                candidate.append(resolvedPart.get(0));
                continue;
            }

            String methodTemplatePath = resolvePathFromMethodCall(trimmedPart, methodPathTemplates);
            if (!methodTemplatePath.isBlank()) {
                candidate.append(methodTemplatePath);
                continue;
            }

            if (looksLikePathVariable(trimmedPart)) {
                candidate.append("{}");
            }
        }

        String rawCandidate = candidate.toString();
        if (rawCandidate.isBlank()) {
            return "";
        }

        String prefixed = rawCandidate.startsWith("/") ? rawCandidate : "/" + rawCandidate;
        String normalized = normalizePathLikeTemplate(prefixed);
        return normalized == null ? "" : normalized;
    }

    private Map<String, String> collectSimplePathMethodTemplates(
            String fileContent,
            Map<String, Set<String>> pathConstants
    ) {
        Map<String, String> templates = new HashMap<>();

        Matcher matcher = SIMPLE_STRING_RETURN_METHOD_PATTERN.matcher(fileContent);
        while (matcher.find()) {
            String methodName = matcher.group(1).trim();
            String returnExpression = matcher.group(2).trim();
            String template = inferPathFragment(returnExpression, pathConstants, Map.of());
            if (!template.isBlank()) {
                templates.put(methodName, template);
            }
        }

        return templates;
    }

    private Map<String, String> collectStringVariablePathTemplates(
            String fileContent,
            Map<String, Set<String>> pathConstants,
            Map<String, String> methodPathTemplates
    ) {
        Map<String, String> templates = new HashMap<>();

        Matcher matcher = STRING_ASSIGNMENT_PATTERN.matcher(fileContent);
        while (matcher.find()) {
            String variableName = matcher.group(1).trim();
            String assignmentExpression = matcher.group(2).trim();
            String template = inferPathFragment(assignmentExpression, pathConstants, methodPathTemplates);
            if (!template.isBlank()) {
                templates.put(variableName, template);
                pathConstants.computeIfAbsent(variableName, ignored -> new LinkedHashSet<>()).add(template);
            }
        }

        return templates;
    }

    private Map<String, Set<String>> copyPathConstants(Map<String, Set<String>> pathConstants) {
        Map<String, Set<String>> copied = new HashMap<>();
        for (Map.Entry<String, Set<String>> entry : pathConstants.entrySet()) {
            copied.put(entry.getKey(), new LinkedHashSet<>(entry.getValue()));
        }
        return copied;
    }

    private String resolvePathFromMethodCall(String expression, Map<String, String> methodPathTemplates) {
        if (expression == null || methodPathTemplates.isEmpty()) {
            return "";
        }

        String trimmed = expression.trim();
        int openParen = trimmed.indexOf('(');
        int closeParen = trimmed.lastIndexOf(')');
        if (openParen <= 0 || closeParen <= openParen) {
            return "";
        }

        String methodRef = trimmed.substring(0, openParen).trim();
        if (methodRef.isBlank()) {
            return "";
        }

        int lastDot = methodRef.lastIndexOf('.');
        String methodName = lastDot >= 0 ? methodRef.substring(lastDot + 1) : methodRef;
        return methodPathTemplates.getOrDefault(methodName, "");
    }

    private List<String> splitByPlus(String expression) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int parenthesesDepth = 0;
        int bracketDepth = 0;
        int braceDepth = 0;
        boolean inString = false;
        char previousChar = 0;

        for (int index = 0; index < expression.length(); index++) {
            char currentChar = expression.charAt(index);

            if (currentChar == '"' && previousChar != '\\') {
                inString = !inString;
            }

            if (!inString) {
                if (currentChar == '(') {
                    parenthesesDepth++;
                } else if (currentChar == ')') {
                    parenthesesDepth = Math.max(0, parenthesesDepth - 1);
                } else if (currentChar == '[') {
                    bracketDepth++;
                } else if (currentChar == ']') {
                    bracketDepth = Math.max(0, bracketDepth - 1);
                } else if (currentChar == '{') {
                    braceDepth++;
                } else if (currentChar == '}') {
                    braceDepth = Math.max(0, braceDepth - 1);
                } else if (currentChar == '+' && parenthesesDepth == 0 && bracketDepth == 0 && braceDepth == 0) {
                    String part = current.toString().trim();
                    if (!part.isEmpty()) {
                        parts.add(part);
                    }
                    current.setLength(0);
                    previousChar = currentChar;
                    continue;
                }
            }

            current.append(currentChar);
            previousChar = currentChar;
        }

        String finalPart = current.toString().trim();
        if (!finalPart.isEmpty()) {
            parts.add(finalPart);
        }

        return parts;
    }

    private List<String> splitArguments(String argumentsText) {
        List<String> arguments = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int parenthesesDepth = 0;
        int bracketDepth = 0;
        int braceDepth = 0;
        boolean inString = false;
        char previousChar = 0;

        for (int index = 0; index < argumentsText.length(); index++) {
            char currentChar = argumentsText.charAt(index);

            if (currentChar == '"' && previousChar != '\\') {
                inString = !inString;
            }

            if (!inString) {
                if (currentChar == '(') {
                    parenthesesDepth++;
                } else if (currentChar == ')') {
                    parenthesesDepth = Math.max(0, parenthesesDepth - 1);
                } else if (currentChar == '[') {
                    bracketDepth++;
                } else if (currentChar == ']') {
                    bracketDepth = Math.max(0, bracketDepth - 1);
                } else if (currentChar == '{') {
                    braceDepth++;
                } else if (currentChar == '}') {
                    braceDepth = Math.max(0, braceDepth - 1);
                } else if (currentChar == ',' && parenthesesDepth == 0 && bracketDepth == 0 && braceDepth == 0) {
                    String argument = current.toString().trim();
                    if (!argument.isEmpty()) {
                        arguments.add(argument);
                    }
                    current.setLength(0);
                    previousChar = currentChar;
                    continue;
                }
            }

            current.append(currentChar);
            previousChar = currentChar;
        }

        String finalArgument = current.toString().trim();
        if (!finalArgument.isEmpty()) {
            arguments.add(finalArgument);
        }

        return arguments;
    }

    private boolean looksLikePathVariable(String argument) {
        String value = argument == null ? "" : argument.trim().toLowerCase(Locale.ROOT);
        if (value.isBlank() || value.equals("null") || value.equals("\"\"")) {
            return false;
        }

        return !value.contains("header")
                && !value.contains("query")
                && !value.contains("body")
                && !value.contains("payload")
                && !value.contains("new hashmap")
                && !value.contains("objectmapper")
                && !value.contains("json")
                && !value.contains("prepare")
                && !value.contains("requestbody")
                && !value.contains("setheader")
                && !value.contains("getheader");
    }

    private Map<String, Set<String>> collectConfigPathHints(Path rootDirectory) {
        Map<String, Set<String>> hints = new HashMap<>();

        try (var pathStream = Files.walk(rootDirectory)) {
            List<Path> configFiles = pathStream
                    .filter(Files::isRegularFile)
                    .filter(this::isConfigFile)
                    .filter(path -> !isMacMetadataPath(path))
                    .toList();

            for (Path configFile : configFiles) {
                collectConfigPathHintsFromFile(configFile, hints);
            }
        } catch (IOException ex) {
            return hints;
        }

        return hints;
    }

    private boolean isConfigFile(Path path) {
        String lowerPath = path.toString().toLowerCase(Locale.ROOT);
        return lowerPath.endsWith(".properties") || lowerPath.endsWith(".yml") || lowerPath.endsWith(".yaml");
    }

    private void collectConfigPathHintsFromFile(Path configFile, Map<String, Set<String>> hints) {
        List<String> lines;
        try {
            lines = Files.readAllLines(configFile);
        } catch (IOException ex) {
            return;
        }

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }

            Matcher matcher = KEY_VALUE_LINE_PATTERN.matcher(trimmed);
            if (!matcher.find()) {
                continue;
            }

            String key = matcher.group(1).trim();
            String rawValue = matcher.group(2).trim();
            String normalizedPath = normalizePath(rawValue);
            if (!isValidEndpointPath(normalizedPath)) {
                continue;
            }

            for (String variant : buildConfigPathVariants(normalizedPath)) {
                hints.computeIfAbsent(key, ignored -> new LinkedHashSet<>()).add(variant);
            }
        }
    }

    private Set<String> buildConfigPathVariants(String normalizedPath) {
        Set<String> variants = new LinkedHashSet<>();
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

        return variants;
    }

    private String combinePaths(String left, String right) {
        String normalizedLeft = normalizePathLikeTemplate(left);
        String normalizedRight = normalizePathLikeTemplate(right);

        if (normalizedLeft == null) {
            return normalizedRight;
        }
        if (normalizedRight == null || normalizedRight.isBlank() || "/".equals(normalizedRight)) {
            return normalizedLeft;
        }
        if (normalizedRight.startsWith(normalizedLeft + "/") || normalizedRight.equals(normalizedLeft)) {
            return normalizedRight;
        }

        String combined = normalizedLeft + (normalizedRight.startsWith("/") ? "" : "/") + normalizedRight;
        return normalizePathLikeTemplate(combined);
    }

    private int countChar(String value, char target) {
        int count = 0;
        for (int index = 0; index < value.length(); index++) {
            if (value.charAt(index) == target) {
                count++;
            }
        }
        return count;
    }

    private void collectPathConstants(Path javaFile, Map<String, Set<String>> pathConstants) {
        List<String> lines;
        try {
            lines = Files.readAllLines(javaFile);
        } catch (IOException ex) {
            return;
        }

        for (String line : lines) {
            Matcher matcher = STRING_CONSTANT_PATTERN.matcher(line);
            while (matcher.find()) {
                String constantName = matcher.group(1);
                String constantValue = normalizePathLikeTemplate(matcher.group(2));
                if (isValidEndpointPath(constantValue)) {
                    pathConstants.computeIfAbsent(constantName, key -> new LinkedHashSet<>()).add(constantValue);
                }
            }

            Matcher enumMatcher = ENUM_PATH_CONSTANT_PATTERN.matcher(line);
            while (enumMatcher.find()) {
                String enumName = enumMatcher.group(1);
                String enumPath = normalizePathLikeTemplate(enumMatcher.group(2));
                if (isValidEndpointPath(enumPath)) {
                    pathConstants.computeIfAbsent(enumName, key -> new LinkedHashSet<>()).add(enumPath);
                }
            }
        }
    }

    private void extractFromClientMethodCall(String line, Set<ApiEndpoint> endpoints) {
        Matcher matcher = CLIENT_METHOD_PATTERN.matcher(line);
        while (matcher.find()) {
            String method = matcher.group(1).toUpperCase(Locale.ROOT);
            String normalizedPath = normalizePath(matcher.group(2));
            if (isValidEndpointPath(normalizedPath)) {
                endpoints.add(new ApiEndpoint(normalizedPath, method));
            }
        }
    }

    private void extractFromHelperMethodCall(String line, Set<ApiEndpoint> endpoints, Map<String, Set<String>> pathConstants) {
        Matcher matcher = HELPER_METHOD_PATTERN.matcher(line);
        while (matcher.find()) {
            String method = matcher.group(1).toUpperCase(Locale.ROOT);
            String requestPathExpression = matcher.group(2).trim();
            for (String resolvedPath : resolvePathExpressions(requestPathExpression, pathConstants)) {
                if (isValidEndpointPath(resolvedPath)) {
                    endpoints.add(new ApiEndpoint(resolvedPath, method));
                }
            }
        }
    }

    private void extractFromHelperMethodCallMultiline(String fileContent, Set<ApiEndpoint> endpoints, Map<String, Set<String>> pathConstants) {
        Matcher matcher = HELPER_METHOD_MULTILINE_PATTERN.matcher(fileContent);
        while (matcher.find()) {
            String method = matcher.group(1).toUpperCase(Locale.ROOT);
            String requestPathExpression = matcher.group(2).trim();
            for (String resolvedPath : resolvePathExpressions(requestPathExpression, pathConstants)) {
                if (isValidEndpointPath(resolvedPath)) {
                    endpoints.add(new ApiEndpoint(resolvedPath, method));
                }
            }
        }
    }

    private void extractFromExchangeCall(String fileContent, Set<ApiEndpoint> endpoints, Map<String, Set<String>> pathConstants) {
        Matcher exchangeMatcher = EXCHANGE_CALL_WITH_METHOD_PATTERN.matcher(fileContent);
        while (exchangeMatcher.find()) {
            String firstArgExpression = exchangeMatcher.group(1);
            String method = exchangeMatcher.group(2).toUpperCase(Locale.ROOT);
            for (String resolvedPath : resolveExchangePathExpressions(firstArgExpression, pathConstants)) {
                if (isValidEndpointPath(resolvedPath)) {
                    endpoints.add(new ApiEndpoint(resolvedPath, method));
                }
            }
        }
    }

    private List<String> resolveExchangePathExpressions(String expression, Map<String, Set<String>> pathConstants) {
        List<String> resolvedPaths = resolvePathExpressions(expression, pathConstants);
        if (!resolvedPaths.isEmpty()) {
            return resolvedPaths;
        }

        Matcher quotedMatcher = QUOTED_PATH_PATTERN.matcher(expression);
        if (quotedMatcher.find()) {
            String normalized = normalizePathLikeTemplate(quotedMatcher.group(1));
            return normalized == null ? List.of() : List.of(normalized);
        }

        return List.of();
    }

    private void extractFromFluentUriCalls(String fileContent, Set<ApiEndpoint> endpoints, Map<String, Set<String>> pathConstants) {
        Matcher directVerbMatcher = FLUENT_METHOD_URI_PATTERN.matcher(fileContent);
        while (directVerbMatcher.find()) {
            String method = directVerbMatcher.group(1).toUpperCase(Locale.ROOT);
            String uriExpression = directVerbMatcher.group(2);
            for (String resolvedPath : resolveExchangePathExpressions(uriExpression, pathConstants)) {
                if (isValidEndpointPath(resolvedPath)) {
                    endpoints.add(new ApiEndpoint(resolvedPath, method));
                }
            }
        }

        Matcher explicitMethodMatcher = METHOD_HTTP_METHOD_URI_PATTERN.matcher(fileContent);
        while (explicitMethodMatcher.find()) {
            String method = explicitMethodMatcher.group(1).toUpperCase(Locale.ROOT);
            String uriExpression = explicitMethodMatcher.group(2);
            for (String resolvedPath : resolveExchangePathExpressions(uriExpression, pathConstants)) {
                if (isValidEndpointPath(resolvedPath)) {
                    endpoints.add(new ApiEndpoint(resolvedPath, method));
                }
            }
        }
    }

    private void extractFromQuotedPaths(String line, Set<ApiEndpoint> endpoints) {
        Matcher pathMatcher = QUOTED_PATH_PATTERN.matcher(line);
        while (pathMatcher.find()) {
            String normalizedPath = normalizePathLikeTemplate(pathMatcher.group(1));
            if (isValidEndpointPath(normalizedPath)) {
                endpoints.add(new ApiEndpoint(normalizedPath, null));
            }
        }
    }

    private void extractFromAnnotation(String line, Set<ApiEndpoint> endpoints) {
        Matcher matcher = ANNOTATION_METHOD_PATH_PATTERN.matcher(line);
        while (matcher.find()) {
            String method = matcher.group(1).replace("Mapping", "").toUpperCase(Locale.ROOT);
            String annotationArgs = matcher.group(2);

            Matcher pathMatcher = QUOTED_PATH_PATTERN.matcher(annotationArgs);
            while (pathMatcher.find()) {
                String normalizedPath = normalizePath(pathMatcher.group(1));
                if (isValidEndpointPath(normalizedPath)) {
                    endpoints.add(new ApiEndpoint(normalizedPath, method));
                }
            }
        }
    }

    private void extractFromRequestMapping(String line, Set<ApiEndpoint> endpoints) {
        Matcher requestMappingMatcher = REQUEST_MAPPING_PATTERN.matcher(line);
        while (requestMappingMatcher.find()) {
            String annotationArgs = requestMappingMatcher.group(1);
            List<String> methods = detectRequestMappingMethods(annotationArgs);

            Matcher pathMatcher = QUOTED_PATH_PATTERN.matcher(annotationArgs);
            while (pathMatcher.find()) {
                String normalizedPath = normalizePath(pathMatcher.group(1));
                if (isValidEndpointPath(normalizedPath)) {
                    if (methods.isEmpty()) {
                        endpoints.add(new ApiEndpoint(normalizedPath, null));
                    } else {
                        for (String method : methods) {
                            endpoints.add(new ApiEndpoint(normalizedPath, method));
                        }
                    }
                }
            }
        }
    }

    private List<String> detectRequestMappingMethods(String annotationArgs) {
        List<String> methods = new ArrayList<>();
        Matcher methodMatcher = METHOD_IN_REQUEST_MAPPING_PATTERN.matcher(annotationArgs);
        while (methodMatcher.find()) {
            methods.add(methodMatcher.group(1).toUpperCase(Locale.ROOT));
        }
        return methods;
    }

    private String normalizePath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return null;
        }

        String path = rawPath.trim();

        if (path.startsWith("http://") || path.startsWith("https://")) {
            try {
                URI uri = new URI(path);
                path = uri.getPath();
            } catch (URISyntaxException ex) {
                path = extractPathFromUrlLikeString(path);
                if (path == null) {
                    return null;
                }
            }
        }

        int queryIndex = path.indexOf('?');
        if (queryIndex >= 0) {
            path = path.substring(0, queryIndex);
        }

        int fragmentIndex = path.indexOf('#');
        if (fragmentIndex >= 0) {
            path = path.substring(0, fragmentIndex);
        }

        if (!path.startsWith("/")) {
            return null;
        }

        path = path.replaceAll("//+", "/");
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }

        return path;
    }

    private String extractPathFromUrlLikeString(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return null;
        }

        int schemeSeparatorIndex = rawUrl.indexOf("://");
        if (schemeSeparatorIndex < 0) {
            return null;
        }

        int hostStartIndex = schemeSeparatorIndex + 3;
        int pathStartIndex = rawUrl.indexOf('/', hostStartIndex);
        if (pathStartIndex < 0 || pathStartIndex >= rawUrl.length()) {
            return null;
        }

        return rawUrl.substring(pathStartIndex);
    }

    private String normalizePathLikeTemplate(String rawPath) {
        String normalizedPath = normalizePath(rawPath);
        if (normalizedPath == null) {
            return null;
        }

        return normalizedPath.replace("%s", "{}");
    }

    private List<String> resolvePathExpressions(String expression, Map<String, Set<String>> pathConstants) {
        String trimmed = expression.trim();

        if (isSimpleQuotedLiteral(trimmed)) {
            String normalized = normalizePathLikeTemplate(trimmed.substring(1, trimmed.length() - 1));
            return normalized == null ? List.of() : List.of(normalized);
        }

        Matcher formatMatcher = STRING_FORMAT_PATTERN.matcher(trimmed);
        if (formatMatcher.find()) {
            String constantRef = formatMatcher.group(1);
            String key = normalizeConstantKey(constantRef);
            return new ArrayList<>(pathConstants.getOrDefault(key, Set.of()));
        }

        Matcher enumTokenMatcher = Pattern.compile("\\b([A-Z][A-Z0-9_]+)\\b").matcher(trimmed);
        while (enumTokenMatcher.find()) {
            String enumToken = enumTokenMatcher.group(1);
            Set<String> resolvedEnumPaths = pathConstants.getOrDefault(enumToken, Set.of());
            if (!resolvedEnumPaths.isEmpty()) {
                return new ArrayList<>(resolvedEnumPaths);
            }
        }

        String key = normalizeConstantKey(trimmed);
        return new ArrayList<>(pathConstants.getOrDefault(key, Set.of()));
    }

    private String normalizeConstantKey(String constantRef) {
        String cleaned = constantRef.trim();
        int lastDot = cleaned.lastIndexOf('.');
        if (lastDot >= 0 && lastDot < cleaned.length() - 1) {
            return cleaned.substring(lastDot + 1);
        }
        return cleaned;
    }

    private boolean isSimpleQuotedLiteral(String expression) {
        if (expression == null) {
            return false;
        }

        String trimmed = expression.trim();
        if (!(trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length() >= 2)) {
            return false;
        }

        return splitByPlus(trimmed).size() == 1;
    }

    private boolean isValidEndpointPath(String path) {
        if (path == null || path.isBlank() || "/".equals(path)) {
            return false;
        }

        String lower = path.toLowerCase(Locale.ROOT);
        return !lower.startsWith("/src/")
                && !lower.startsWith("/target/")
                && !lower.endsWith(".java")
                && !lower.endsWith(".class");
    }

    private boolean isMacMetadataPath(Path path) {
        String normalized = path.toString().replace('\\', '/');
        String fileName = path.getFileName() != null ? path.getFileName().toString() : "";
        return normalized.contains("/__MACOSX/") || fileName.startsWith("._");
    }
}
