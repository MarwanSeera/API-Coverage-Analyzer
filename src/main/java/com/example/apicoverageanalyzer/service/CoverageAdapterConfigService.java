package com.example.apicoverageanalyzer.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

@Service
public class CoverageAdapterConfigService {

    private static final String ADAPTERS_FILE = "coverage-adapters.properties";
    private static final String METHOD_ALIASES_KEY = "coverage.method.aliases";

    private final Map<String, String> methodAliases;

    public CoverageAdapterConfigService() {
        this.methodAliases = Collections.unmodifiableMap(loadMethodAliases());
    }

    public String normalizeMethodAlias(String method) {
        if (method == null || method.isBlank()) {
            return null;
        }

        String normalized = method.trim().toUpperCase(Locale.ROOT);
        String aliasMatch = methodAliases.get(normalized.toLowerCase(Locale.ROOT));
        return aliasMatch == null ? normalized : aliasMatch;
    }

    private Map<String, String> loadMethodAliases() {
        Map<String, String> aliases = new LinkedHashMap<>();
        Properties properties = new Properties();

        ClassPathResource resource = new ClassPathResource(ADAPTERS_FILE);
        if (!resource.exists()) {
            return aliases;
        }

        try (InputStream inputStream = resource.getInputStream()) {
            properties.load(inputStream);
        } catch (IOException ex) {
            return aliases;
        }

        String rawAliases = properties.getProperty(METHOD_ALIASES_KEY, "");
        for (String token : rawAliases.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isBlank() || !trimmed.contains(":")) {
                continue;
            }

            String[] parts = trimmed.split(":", 2);
            String alias = parts[0].trim().toLowerCase(Locale.ROOT);
            String method = parts[1].trim().toUpperCase(Locale.ROOT);
            if (!alias.isBlank() && !method.isBlank()) {
                aliases.put(alias, method);
            }
        }

        return aliases;
    }
}
