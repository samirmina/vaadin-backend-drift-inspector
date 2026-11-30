package com.backendmcp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class ConfigLoader {

    ConfigLoader() {
        // Package-private constructor for testing
    }

    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());
    private static final Set<String> VALID_SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Set<String> VALID_SEVERITY_WITH_INFO = Set.of("INFO", "LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Set<String> VALID_CONFIDENCES = Set.of("LOW", "MEDIUM", "HIGH");
    private static final Set<String> VALID_FORMATS = Set.of("JSON", "TEXT", "MERMAID");

    public static DriftInspectorConfig load(Path configFile) {
        if (configFile == null || !Files.exists(configFile)) {
            return DriftInspectorConfig.defaults();
        }
        
        try {
            DriftInspectorConfig config = YAML_MAPPER.readValue(Files.readAllBytes(configFile), DriftInspectorConfig.class);
            validate(config, configFile);
            return config;
        } catch (IOException e) {
            throw new RuntimeException("Failed to load config from " + configFile, e);
        }
    }

    private static void validate(DriftInspectorConfig config, Path configFile) {
        List<String> errors = new ArrayList<>();
        
        // Validate severity values
        validateSeverity(config.severity.ENTITY_FIELD, "ENTITY_FIELD", errors);
        validateSeverity(config.severity.ORPHANED_BINDING, "ORPHANED_BINDING", errors);
        validateSeverity(config.severity.SERVICE_METHOD, "SERVICE_METHOD", errors);
        validateSeverity(config.severity.CONTROLLER_ENDPOINT, "CONTROLLER_ENDPOINT", errors);
        
        // Validate output format
        if (!VALID_FORMATS.contains(config.output.format.toUpperCase())) {
            errors.add("output.format must be one of: " + VALID_FORMATS);
        }
        
        // Validate annotation class name if enabled
        if (config.annotation.enabled && (config.annotation.className == null || config.annotation.className.isBlank())) {
            errors.add("annotation.className is required when annotation.enabled is true");
        }

        // Validate coverage thresholds are within 0-100 range
        validateCoverageThreshold("coverageThreshold.minLineCoveragePercent", config.coverageThreshold.minLineCoveragePercent, errors);
        validateCoverageThreshold("coverageThreshold.minBranchCoveragePercent", config.coverageThreshold.minBranchCoveragePercent, errors);
        validateCoverageThreshold("coverageThreshold.minMethodCoveragePercent", config.coverageThreshold.minMethodCoveragePercent, errors);
        validateCoverageThreshold("coverageThreshold.minClassCoveragePercent", config.coverageThreshold.minClassCoveragePercent, errors);

        if (config.precision == null) {
            config.precision = new DriftInspectorConfig.PrecisionConfig();
        }
        if (config.precision.minSeverity == null || !VALID_SEVERITY_WITH_INFO.contains(config.precision.minSeverity.toUpperCase())) {
            errors.add("precision.minSeverity must be one of: " + VALID_SEVERITY_WITH_INFO);
        }
        if (config.precision.minConfidence == null || !VALID_CONFIDENCES.contains(config.precision.minConfidence.toUpperCase())) {
            errors.add("precision.minConfidence must be one of: " + VALID_CONFIDENCES);
        }
        if (config.precision.includeRuleIds == null) config.precision.includeRuleIds = new ArrayList<>();
        if (config.precision.excludeRuleIds == null) config.precision.excludeRuleIds = new ArrayList<>();

        if (!errors.isEmpty()) {
            StringBuilder sb = new StringBuilder("Config validation failed for ").append(configFile).append(":\n");
            for (String error : errors) {
                sb.append("  - ").append(error).append("\n");
            }
            throw new IllegalArgumentException(sb.toString());
        }

        // Normalize values only after validation passes
        config.severity.ENTITY_FIELD = config.severity.ENTITY_FIELD.toUpperCase();
        config.severity.ORPHANED_BINDING = config.severity.ORPHANED_BINDING.toUpperCase();
        config.severity.SERVICE_METHOD = config.severity.SERVICE_METHOD.toUpperCase();
        config.severity.CONTROLLER_ENDPOINT = config.severity.CONTROLLER_ENDPOINT.toUpperCase();
        config.output.format = config.output.format.toUpperCase();
        config.precision.minSeverity = config.precision.minSeverity.toUpperCase();
        config.precision.minConfidence = config.precision.minConfidence.toUpperCase();
    }

    private static void validateCoverageThreshold(String fieldName, double value, List<String> errors) {
        if (value < 0.0 || value > 100.0) {
            errors.add(fieldName + " must be between 0.0 and 100.0, got: " + value);
        }
    }
    
    private static void validateSeverity(String value, String fieldName, List<String> errors) {
        if (value == null || !VALID_SEVERITIES.contains(value.toUpperCase())) {
            errors.add(fieldName + " must be one of: " + VALID_SEVERITIES);
        }
    }
}