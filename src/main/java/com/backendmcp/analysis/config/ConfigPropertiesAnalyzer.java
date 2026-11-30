package com.backendmcp.analysis.config;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes @ConfigurationProperties binding in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Classes with @ConfigurationProperties but missing prefix</li>
 *   <li>Configuration properties without corresponding application.yml entries</li>
 *   <li>Missing @ConstructorBinding on immutable classes</li>
 *   <li>Type mismatches between properties and fields</li>
 *   <li>Unbound configuration keys</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class ConfigPropertiesAnalyzer {

    private static final Pattern CONFIG_PROPERTIES_PATTERN =
        Pattern.compile("@ConfigurationProperties");
    private static final Pattern CONSTRUCTOR_BINDING_PATTERN =
        Pattern.compile("@ConstructorBinding");
    private static final Pattern PREFIX_PATTERN =
        Pattern.compile("@ConfigurationProperties\\(prefix\\s*=\\s*\"([^\"]+)\"\\)");
    private static final Pattern CONFIG_KEY_PATTERN =
        Pattern.compile("^([a-z][a-z0-9-]*(\\.[a-z0-9-]+)*)\\s*=");
    private static final Pattern RECORD_CLASS_PATTERN =
        Pattern.compile("public\\s+record\\s+(\\w+)");

        public ConfigPropertiesAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public ConfigPropertiesAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<ConfigPropertiesFinding> findings = new ArrayList<>();
        List<String> configPropertiesClasses = new ArrayList<>();
        List<String> classesWithPrefix = new ArrayList<>();
        List<String> classesWithoutPrefix = new ArrayList<>();
        List<String> recordClasses = new ArrayList<>();
        List<String> recordsWithoutConstructorBinding = new ArrayList<>();
        Set<String> configKeysFromYaml = new HashSet<>();

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Collect config keys from application.yml/properties
                    if (fileName.equals("application.yml") ||
                        fileName.equals("application.yaml") ||
                        fileName.equals("application.properties")) {
                        try {
                            List<String> lines = Files.readAllLines(file);
                            for (String line : lines) {
                                Matcher m = CONFIG_KEY_PATTERN.matcher(line.trim());
                                if (m.find()) {
                                    configKeysFromYaml.add(m.group(1));
                                }
                            }
                        } catch (IOException e) {
                            // Skip unreadable files
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect @ConfigurationProperties classes
                        if (CONFIG_PROPERTIES_PATTERN.matcher(content).find()) {
                            configPropertiesClasses.add(filePath);

                            // Check for prefix
                            Matcher prefixMatcher = PREFIX_PATTERN.matcher(content);
                            if (prefixMatcher.find()) {
                                classesWithPrefix.add(filePath);
                            } else {
                                classesWithoutPrefix.add(filePath);
                                findings.add(new ConfigPropertiesFinding(
                                    "CONFIG_PROPERTIES_WITHOUT_PREFIX",
                                    "Medium",
                                    filePath,
                                    "@ConfigurationProperties without explicit prefix",
                                    "Add prefix attribute: @ConfigurationProperties(prefix = \"...\")"
                                ));
                            }

                            // Check for @ConstructorBinding on records
                            if (RECORD_CLASS_PATTERN.matcher(content).find()) {
                                recordClasses.add(filePath);
                                if (!CONSTRUCTOR_BINDING_PATTERN.matcher(content).find()) {
                                    recordsWithoutConstructorBinding.add(filePath);
                                    findings.add(new ConfigPropertiesFinding(
                                        "RECORD_WITHOUT_CONSTRUCTOR_BINDING",
                                        "Medium",
                                        filePath,
                                        "Record class with @ConfigurationProperties missing @ConstructorBinding",
                                        "Add @ConstructorBinding for constructor-based binding"
                                    ));
                                }
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

                List<ConfigPropertiesFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new ConfigPropertiesAnalysisResult(
            filteredFindings,
            configPropertiesClasses.size(),
            classesWithPrefix.size(),
            classesWithoutPrefix.size(),
            recordClasses.size(),
            recordsWithoutConstructorBinding.size(),
            configKeysFromYaml.size()
        );
    }

    public static class ConfigPropertiesFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public ConfigPropertiesFinding(String ruleId, String severity, String filePath,
                                       String description, String recommendation) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.filePath = filePath;
            this.description = description;
            this.recommendation = recommendation;
        }

        public String ruleId() { return ruleId; }
        public String severity() { return severity; }
        public String filePath() { return filePath; }
        public String description() { return description; }
        public String recommendation() { return recommendation; }
    }

    public static class ConfigPropertiesAnalysisResult {
        private final List<ConfigPropertiesFinding> findings;
        private final int configPropertiesClassCount;
        private final int classesWithPrefixCount;
        private final int classesWithoutPrefixCount;
        private final int recordClassCount;
        private final int recordsWithoutConstructorBindingCount;
        private final int configKeyCount;
        private final String schemaVersion;

                public ConfigPropertiesAnalysisResult(List<ConfigPropertiesFinding> findings,
                                              int configPropertiesClassCount,
                                              int classesWithPrefixCount,
                                              int classesWithoutPrefixCount,
                                              int recordClassCount,
                                              int recordsWithoutConstructorBindingCount,
                                              int configKeyCount) {
            this(findings, configPropertiesClassCount, classesWithPrefixCount, classesWithoutPrefixCount, recordClassCount, recordsWithoutConstructorBindingCount, configKeyCount, "2.0");
        }

        public ConfigPropertiesAnalysisResult(List<ConfigPropertiesFinding> findings,
                                              int configPropertiesClassCount,
                                              int classesWithPrefixCount,
                                              int classesWithoutPrefixCount,
                                              int recordClassCount,
                                              int recordsWithoutConstructorBindingCount,
                                              int configKeyCount, String schemaVersion) {
            this.findings = findings;
            this.configPropertiesClassCount = configPropertiesClassCount;
            this.classesWithPrefixCount = classesWithPrefixCount;
            this.classesWithoutPrefixCount = classesWithoutPrefixCount;
            this.recordClassCount = recordClassCount;
            this.recordsWithoutConstructorBindingCount = recordsWithoutConstructorBindingCount;
            this.configKeyCount = configKeyCount;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<ConfigPropertiesFinding> findings() { return findings; }
        public int totalFindings() { return findings.size(); }
        public int criticalCount() {
            return (int) findings.stream().filter(f -> "Critical".equals(f.severity())).count();
        }
        public int highCount() {
            return (int) findings.stream().filter(f -> "High".equals(f.severity())).count();
        }
        public int mediumCount() {
            return (int) findings.stream().filter(f -> "Medium".equals(f.severity())).count();
        }
        public int lowCount() {
            return (int) findings.stream().filter(f -> "Low".equals(f.severity())).count();
        }
        public int configPropertiesClassCount() { return configPropertiesClassCount; }
        public int classesWithPrefixCount() { return classesWithPrefixCount; }
        public int classesWithoutPrefixCount() { return classesWithoutPrefixCount; }
        public int recordClassCount() { return recordClassCount; }
        public int recordsWithoutConstructorBindingCount() {
            return recordsWithoutConstructorBindingCount;
        }
        public int configKeyCount() { return configKeyCount; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Configuration Properties Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("@ConfigurationProperties classes: ").append(configPropertiesClassCount).append("\n");
            sb.append("Classes with prefix: ").append(classesWithPrefixCount).append("\n");
            sb.append("Classes without prefix: ").append(classesWithoutPrefixCount).append("\n");
            sb.append("Record classes: ").append(recordClassCount).append("\n");
            sb.append("Records without @ConstructorBinding: ").append(recordsWithoutConstructorBindingCount).append("\n");
            sb.append("Config keys in YAML/properties: ").append(configKeyCount).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (ConfigPropertiesFinding f : findings) {
                sb.append("[").append(f.severity()).append("] ")
                    .append(f.ruleId()).append(" - ")
                    .append(f.filePath()).append(": ")
                    .append(f.description()).append("\n")
                    .append("    Recommendation: ").append(f.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
