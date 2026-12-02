package com.backendmcp.config;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Validates drift-inspector.yaml and application.properties configuration files
 * before analysis runs, catching misconfigurations early.
 */
public final class ConfigValidator {
    private static final Logger log = LoggerFactory.getLogger(ConfigValidator.class);

    private ConfigValidator() {}

    /**
     * Validation result — structured data for programmatic consumption.
     */
    public static class ValidationResult {
        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
        public final String schemaVersion;
        public final boolean valid;
        public final List<String> errors;
        public final List<String> warnings;
        public final List<String> info;

        public ValidationResult(boolean valid, List<String> errors, List<String> warnings, List<String> info) {
            this("2.0", valid, errors, warnings, info);
        }

        public ValidationResult(String schemaVersion, boolean valid, List<String> errors, List<String> warnings, List<String> info) {
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
            this.valid = valid;
            this.errors = errors == null ? List.of() : errors;
            this.warnings = warnings == null ? List.of() : warnings;
            this.info = info == null ? List.of() : info;
        }

        public String schemaVersion() { return schemaVersion; }

        public String toSummary() {
            return "ConfigValidation[schemaVersion=" + schemaVersion + ", valid=" + valid + ", errors=" + errors.size() + ", warnings=" + warnings.size() + "]";
        }

        public Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("schemaVersion", schemaVersion);
            result.put("valid", valid);
            result.put("errors", errors);
            result.put("warnings", warnings);
            result.put("info", info);
            return result;
        }
    }

    /**
     * Validates the drift-inspector.yaml config file at the given path.
     * If configFile is null, validates defaults and checks for missing config file warning.
     */
    public static ValidationResult validate(Path projectRoot, Path configFile) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> info = new ArrayList<>();

        // Check config file existence
        if (configFile == null) {
            configFile = projectRoot.resolve("drift-inspector.yaml");
            if (!Files.exists(configFile)) {
                warnings.add("No drift-inspector.yaml found at " + configFile + " — using defaults");
                info.add("Config path: (defaults)");
                return new ValidationResult(true, errors, warnings, info);
            }
        } else {
            info.add("Config path: " + configFile);
        }

        // Check file readability
        if (!Files.isRegularFile(configFile)) {
            errors.add("Config path is not a regular file: " + configFile);
            return new ValidationResult(false, errors, warnings, info);
        }
        if (!Files.isReadable(configFile)) {
            errors.add("Config file is not readable: " + configFile);
            return new ValidationResult(false, errors, warnings, info);
        }

        // Parse YAML
        ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());
        try {
            Map<String, Object> raw = yamlMapper.readValue(Files.readAllBytes(configFile), Map.class);
            if (raw == null) {
                raw = Map.of();
            }
            info.add("YAML parsed successfully");
        } catch (JsonParseException e) {
            errors.add("Invalid YAML syntax: " + e.getMessage());
            return new ValidationResult(false, errors, warnings, info);
        } catch (IOException e) {
            errors.add("Failed to read config file: " + e.getMessage());
            return new ValidationResult(false, errors, warnings, info);
        }

        // Validate using ConfigLoader (catches severity, format, annotation issues)
        try {
            DriftInspectorConfig config = ConfigLoader.load(configFile);
            info.add("ConfigLoader validation passed");
            info.add("Exclude paths: " + config.exclude.paths.size());
            info.add("Exclude methods: " + config.exclude.methods.size());
            info.add("Output format: " + config.output.format);
            info.add("Annotation enabled: " + config.annotation.enabled);
        } catch (IllegalArgumentException e) {
            errors.add(e.getMessage());
            return new ValidationResult(false, errors, warnings, info);
        } catch (Exception e) {
            errors.add("Unexpected error loading config: " + e.getMessage());
            return new ValidationResult(false, errors, warnings, info);
        }

        // Check application.properties if present
        Path appProps = projectRoot.resolve("src/main/resources/application.properties");
        if (Files.exists(appProps)) {
            info.add("Found application.properties");
            try {
                List<String> lines = Files.readAllLines(appProps);
                boolean hasDataSource = lines.stream().anyMatch(l -> l.contains("spring.datasource"));
                boolean hasJpa = lines.stream().anyMatch(l -> l.contains("spring.jpa"));
                if (hasDataSource && !hasJpa) {
                    warnings.add("spring.datasource is configured but spring.jpa is not — JPA features may not work");
                }
                if (!hasDataSource && hasJpa) {
                    warnings.add("spring.jpa is configured but spring.datasource is not — database connection will fail");
                }
            } catch (IOException e) {
                warnings.add("Could not read application.properties: " + e.getMessage());
            }
        } else {
            info.add("No application.properties found (optional)");
        }

        boolean valid = errors.isEmpty();
        return new ValidationResult(valid, errors, warnings, info);
    }

    public static void main(String[] args) throws Exception {
        Path projectRoot = Path.of(args.length > 0 ? args[0] : ".");
        Path configFile = args.length > 1 ? Path.of(args[1]) : null;
        ValidationResult result = validate(projectRoot, configFile);
        ObjectMapper mapper = new ObjectMapper();
        log.info("{}", mapper.writerWithDefaultPrettyPrinter().writeValueAsString(result.toMap()));
        System.exit(result.valid ? 0 : 1);
    }
}
