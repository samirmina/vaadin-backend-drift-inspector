package com.backendmcp.analysis.health;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes Spring Boot Actuator health configuration in a backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing Actuator dependency</li>
 *   <li>Missing health indicator configuration</li>
 *   <li>Custom health indicators without implementation</li>
 *   <li>Sensitive actuator endpoints exposed</li>
 *   <li>Missing management endpoints configuration</li>
 *   <li>Health endpoint not configured</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class HealthAnalyzer {

    private static final Pattern ACTUATOR_DEP_PATTERN =
        Pattern.compile("spring-boot-starter-actuator");
    private static final Pattern HEALTH_INDICATOR_PATTERN =
        Pattern.compile("implements\\s+HealthIndicator");
    private static final Pattern MANAGEMENT_ENDPOINTS_PATTERN =
        Pattern.compile("management\\.endpoints");
    private static final Pattern HEALTH_ENDPOINT_PATTERN =
        Pattern.compile("management\\.endpoint\\.health");
    private static final Pattern ENDPOINT_EXPOSURE_PATTERN =
        Pattern.compile("endpoints\\.web\\.exposure\\.include");
    private static final Pattern CUSTOM_HEALTH_INDICATOR_PATTERN =
        Pattern.compile("@Component.*\\n.*implements\\s+HealthIndicator");

        public HealthAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public HealthAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<HealthFinding> findings = new ArrayList<>();
        List<String> customHealthIndicators = new ArrayList<>();
        List<String> sensitiveEndpoints = new ArrayList<>();
        AtomicBoolean hasActuatorDep = new AtomicBoolean(false);
        AtomicBoolean hasHealthIndicator = new AtomicBoolean(false);
        AtomicBoolean hasManagementEndpointsConfig = new AtomicBoolean(false);
        AtomicBoolean hasHealthEndpointConfig = new AtomicBoolean(false);
        AtomicBoolean hasEndpointExposureConfig = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Check pom.xml/build.gradle for actuator dependency
                    if (fileName.equals("pom.xml") || fileName.equals("build.gradle") ||
                        fileName.equals("build.gradle.kts")) {
                        try {
                            String content = Files.readString(file);
                            if (ACTUATOR_DEP_PATTERN.matcher(content).find()) {
                                hasActuatorDep.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    // Check application config
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (MANAGEMENT_ENDPOINTS_PATTERN.matcher(content).find()) {
                                hasManagementEndpointsConfig.set(true);
                            }
                            if (HEALTH_ENDPOINT_PATTERN.matcher(content).find()) {
                                hasHealthEndpointConfig.set(true);
                            }
                            if (ENDPOINT_EXPOSURE_PATTERN.matcher(content).find()) {
                                hasEndpointExposureConfig.set(true);
                                // Check for sensitive endpoints
                                Matcher m = ENDPOINT_EXPOSURE_PATTERN.matcher(content);
                                if (m.find()) {
                                    String exposeValue = m.group();
                                    if (exposeValue.contains("*") ||
                                        exposeValue.contains("env") ||
                                        exposeValue.contains("beans") ||
                                        exposeValue.contains("mappings") ||
                                        exposeValue.contains("trace")) {
                                        sensitiveEndpoints.add(filePath);
                                    }
                                }
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect custom HealthIndicator implementations
                            if (HEALTH_INDICATOR_PATTERN.matcher(content).find()) {
                                customHealthIndicators.add(filePath);
                                hasHealthIndicator.set(true);
                            }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing actuator dependency
        if (!hasActuatorDep.get()) {
            findings.add(new HealthFinding(
                "MISSING_ACTUATOR_DEPENDENCY",
                "Medium",
                backendRoot.toString(),
                "spring-boot-starter-actuator dependency not found",
                "Add spring-boot-starter-actuator for health monitoring"
            ));
        }

        // Check for missing health indicator
        if (hasActuatorDep.get() && !hasHealthIndicator.get()) {
            findings.add(new HealthFinding(
                "MISSING_HEALTH_INDICATOR",
                "Low",
                backendRoot.toString(),
                "Actuator present but no custom HealthIndicator implemented",
                "Implement HealthIndicator for custom health checks (database, external services)"
            ));
        }

        // Check for missing management endpoints config
        if (hasActuatorDep.get() && !hasManagementEndpointsConfig.get()) {
            findings.add(new HealthFinding(
                "MISSING_MANAGEMENT_CONFIG",
                "Low",
                backendRoot.toString(),
                "Actuator present but no management.endpoints configuration",
                "Add management.endpoints.web.exposure.include=health,info"
            ));
        }

        // Check for missing health endpoint config
        if (hasActuatorDep.get() && !hasHealthEndpointConfig.get()) {
            findings.add(new HealthFinding(
                "MISSING_HEALTH_ENDPOINT_CONFIG",
                "Low",
                backendRoot.toString(),
                "Actuator present but no management.endpoint.health configuration",
                "Add management.endpoint.health.show-details=when_authorized"
            ));
        }

        // Check for missing endpoint exposure config
        if (hasActuatorDep.get() && !hasEndpointExposureConfig.get()) {
            findings.add(new HealthFinding(
                "MISSING_ENDPOINT_EXPOSURE",
                "Low",
                backendRoot.toString(),
                "Actuator present but no endpoint exposure configuration",
                "Add management.endpoints.web.exposure.include=health"
            ));
        }

        // Check for sensitive endpoint exposure
        if (!sensitiveEndpoints.isEmpty()) {
            findings.add(new HealthFinding(
                "SENSITIVE_ENDPOINTS_EXPOSED",
                "High",
                backendRoot.toString(),
                "Sensitive actuator endpoints exposed (env, beans, mappings, trace, or all)",
                "Restrict exposure to health and info only in production"
            ));
        }

                List<HealthFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new HealthAnalysisResult(
            filteredFindings,
            customHealthIndicators.size(),
            sensitiveEndpoints.size(),
            hasActuatorDep.get(),
            hasHealthIndicator.get(),
            hasManagementEndpointsConfig.get(),
            hasHealthEndpointConfig.get(),
            hasEndpointExposureConfig.get()
        );
    }

    public static class HealthFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public HealthFinding(String ruleId, String severity, String filePath,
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

    public static class HealthAnalysisResult {
        private final List<HealthFinding> findings;
        private final int customHealthIndicatorCount;
        private final int sensitiveEndpointCount;
        private final boolean hasActuatorDep;
        private final boolean hasHealthIndicator;
        private final boolean hasManagementEndpointsConfig;
        private final boolean hasHealthEndpointConfig;
        private final boolean hasEndpointExposureConfig;
        private final String schemaVersion;

                public HealthAnalysisResult(List<HealthFinding> findings,
                                    int customHealthIndicatorCount,
                                    int sensitiveEndpointCount,
                                    boolean hasActuatorDep,
                                    boolean hasHealthIndicator,
                                    boolean hasManagementEndpointsConfig,
                                    boolean hasHealthEndpointConfig,
                                    boolean hasEndpointExposureConfig) {
            this(findings, customHealthIndicatorCount, sensitiveEndpointCount, hasActuatorDep, hasHealthIndicator, hasManagementEndpointsConfig, hasHealthEndpointConfig, hasEndpointExposureConfig, "2.0");
        }

        public HealthAnalysisResult(List<HealthFinding> findings,
                                    int customHealthIndicatorCount,
                                    int sensitiveEndpointCount,
                                    boolean hasActuatorDep,
                                    boolean hasHealthIndicator,
                                    boolean hasManagementEndpointsConfig,
                                    boolean hasHealthEndpointConfig,
                                    boolean hasEndpointExposureConfig, String schemaVersion) {
            this.findings = findings;
            this.customHealthIndicatorCount = customHealthIndicatorCount;
            this.sensitiveEndpointCount = sensitiveEndpointCount;
            this.hasActuatorDep = hasActuatorDep;
            this.hasHealthIndicator = hasHealthIndicator;
            this.hasManagementEndpointsConfig = hasManagementEndpointsConfig;
            this.hasHealthEndpointConfig = hasHealthEndpointConfig;
            this.hasEndpointExposureConfig = hasEndpointExposureConfig;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<HealthFinding> findings() { return findings; }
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
        public int customHealthIndicatorCount() { return customHealthIndicatorCount; }
        public int sensitiveEndpointCount() { return sensitiveEndpointCount; }
        public boolean hasActuatorDep() { return hasActuatorDep; }
        public boolean hasHealthIndicator() { return hasHealthIndicator; }
        public boolean hasManagementEndpointsConfig() { return hasManagementEndpointsConfig; }
        public boolean hasHealthEndpointConfig() { return hasHealthEndpointConfig; }
        public boolean hasEndpointExposureConfig() { return hasEndpointExposureConfig; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Health Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Has actuator dependency: ").append(hasActuatorDep).append("\n");
            sb.append("Custom HealthIndicators: ").append(customHealthIndicatorCount).append("\n");
            sb.append("Has management endpoints config: ").append(hasManagementEndpointsConfig).append("\n");
            sb.append("Has health endpoint config: ").append(hasHealthEndpointConfig).append("\n");
            sb.append("Has endpoint exposure config: ").append(hasEndpointExposureConfig).append("\n");
            sb.append("Sensitive endpoints exposed: ").append(sensitiveEndpointCount).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (HealthFinding f : findings) {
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
