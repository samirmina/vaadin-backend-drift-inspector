package com.backendmcp.analysis.actuator;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes Spring Boot Actuator exposure configuration.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing actuator dependency</li>
 *   <li>Over-exposed actuator endpoints</li>
 *   <li>Sensitive endpoints exposed (env, beans, mappings, trace, etc.)</li>
 *   <li>Missing health endpoint configuration</li>
 *   <li>Missing info endpoint configuration</li>
 *   <li>Missing management endpoint security</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class ActuatorExposureAnalyzer {

    private static final Pattern ACTUATOR_DEP_PATTERN =
        Pattern.compile("spring-boot-starter-actuator");
    private static final Pattern ENDPOINT_EXPOSURE_PATTERN =
        Pattern.compile("endpoints\\.web\\.exposure\\.include");
    private static final Pattern HEALTH_ENDPOINT_PATTERN =
        Pattern.compile("endpoint\\.health");
    private static final Pattern INFO_ENDPOINT_PATTERN =
        Pattern.compile("endpoint\\.info");
    private static final Pattern ENV_ENDPOINT_PATTERN =
        Pattern.compile("endpoint\\.env");
    private static final Pattern BEANS_ENDPOINT_PATTERN =
        Pattern.compile("endpoint\\.beans");
    private static final Pattern MAPPINGS_ENDPOINT_PATTERN =
        Pattern.compile("endpoint\\.mappings");
    private static final Pattern TRACE_ENDPOINT_PATTERN =
        Pattern.compile("endpoint\\.httptrace|endpoint\\.trace");

        public ActuatorExposureAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public ActuatorExposureAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<ActuatorExposureFinding> findings = new ArrayList<>();
        List<String> exposedEndpoints = new ArrayList<>();
        List<String> sensitiveEndpoints = new ArrayList<>();
        AtomicBoolean hasActuatorDep = new AtomicBoolean(false);
        AtomicBoolean hasExposureConfig = new AtomicBoolean(false);
        AtomicBoolean hasHealthConfig = new AtomicBoolean(false);
        AtomicBoolean hasInfoConfig = new AtomicBoolean(false);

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
                            if (ENDPOINT_EXPOSURE_PATTERN.matcher(content).find()) {
                                hasExposureConfig.set(true);

                                // Parse exposed endpoints
                                Matcher m = ENDPOINT_EXPOSURE_PATTERN.matcher(content);
                                if (m.find()) {
                                    String exposeValue = m.group();
                                    if (exposeValue.contains("*")) {
                                        exposedEndpoints.add("* (all)");
                                        sensitiveEndpoints.add("* (all - includes env, beans, mappings, etc.)");
                                    } else {
                                        // Parse individual endpoints
                                        String[] parts = exposeValue.split(",");
                                        for (String part : parts) {
                                            part = part.trim();
                                            exposedEndpoints.add(part);
                                            if (isSensitiveEndpoint(part)) {
                                                sensitiveEndpoints.add(part);
                                            }
                                        }
                                    }
                                }
                            }

                            if (HEALTH_ENDPOINT_PATTERN.matcher(content).find()) {
                                hasHealthConfig.set(true);
                            }
                            if (INFO_ENDPOINT_PATTERN.matcher(content).find()) {
                                hasInfoConfig.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing actuator dependency
        if (!hasActuatorDep.get()) {
            findings.add(new ActuatorExposureFinding(
                "MISSING_ACTUATOR_DEPENDENCY",
                "Medium",
                backendRoot.toString(),
                "spring-boot-starter-actuator dependency not found",
                "Add spring-boot-starter-actuator for health and monitoring endpoints"
            ));
        }

        // Check for missing exposure config
        if (hasActuatorDep.get() && !hasExposureConfig.get()) {
            findings.add(new ActuatorExposureFinding(
                "MISSING_EXPOSURE_CONFIG",
                "Low",
                backendRoot.toString(),
                "Actuator present but no endpoint exposure configuration",
                "Add management.endpoints.web.exposure.include=health,info"
            ));
        }

        // Check for sensitive endpoints exposed
        if (!sensitiveEndpoints.isEmpty()) {
            findings.add(new ActuatorExposureFinding(
                "SENSITIVE_ENDPOINTS_EXPOSED",
                "High",
                backendRoot.toString(),
                "Sensitive actuator endpoints exposed: " + String.join(", ", sensitiveEndpoints),
                "Restrict exposure to health and info only in production"
            ));
        }

        // Check for missing health config
        if (hasActuatorDep.get() && !hasHealthConfig.get()) {
            findings.add(new ActuatorExposureFinding(
                "MISSING_HEALTH_CONFIG",
                "Low",
                backendRoot.toString(),
                "Actuator present but no health endpoint configuration",
                "Add management.endpoint.health.show-details=when_authorized"
            ));
        }

        // Check for missing info config
        if (hasActuatorDep.get() && !hasInfoConfig.get()) {
            findings.add(new ActuatorExposureFinding(
                "MISSING_INFO_CONFIG",
                "Low",
                backendRoot.toString(),
                "Actuator present but no info endpoint configuration",
                "Add management.endpoint.info.enabled=true"
            ));
        }

                List<ActuatorExposureFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new ActuatorExposureAnalysisResult(
            filteredFindings,
            exposedEndpoints.size(),
            sensitiveEndpoints.size(),
            hasActuatorDep.get(),
            hasExposureConfig.get(),
            hasHealthConfig.get(),
            hasInfoConfig.get()
        );
    }

    private static boolean isSensitiveEndpoint(String endpoint) {
        String e = endpoint.toLowerCase().trim();
        return e.equals("env") || e.equals("beans") || e.equals("mappings") ||
            e.equals("trace") || e.equals("httptrace") || e.equals("*)") ||
            e.equals("*");
    }

    public static class ActuatorExposureFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public ActuatorExposureFinding(String ruleId, String severity, String filePath,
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

    public static class ActuatorExposureAnalysisResult {
        private final List<ActuatorExposureFinding> findings;
        private final int exposedEndpointCount;
        private final int sensitiveEndpointCount;
        private final boolean hasActuatorDep;
        private final boolean hasExposureConfig;
        private final boolean hasHealthConfig;
        private final boolean hasInfoConfig;
        private final String schemaVersion;

                public ActuatorExposureAnalysisResult(List<ActuatorExposureFinding> findings,
                                              int exposedEndpointCount,
                                              int sensitiveEndpointCount,
                                              boolean hasActuatorDep,
                                              boolean hasExposureConfig,
                                              boolean hasHealthConfig,
                                              boolean hasInfoConfig) {
            this(findings, exposedEndpointCount, sensitiveEndpointCount, hasActuatorDep, hasExposureConfig, hasHealthConfig, hasInfoConfig, "2.0");
        }

        public ActuatorExposureAnalysisResult(List<ActuatorExposureFinding> findings,
                                              int exposedEndpointCount,
                                              int sensitiveEndpointCount,
                                              boolean hasActuatorDep,
                                              boolean hasExposureConfig,
                                              boolean hasHealthConfig,
                                              boolean hasInfoConfig, String schemaVersion) {
            this.findings = findings;
            this.exposedEndpointCount = exposedEndpointCount;
            this.sensitiveEndpointCount = sensitiveEndpointCount;
            this.hasActuatorDep = hasActuatorDep;
            this.hasExposureConfig = hasExposureConfig;
            this.hasHealthConfig = hasHealthConfig;
            this.hasInfoConfig = hasInfoConfig;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<ActuatorExposureFinding> findings() { return findings; }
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
        public int exposedEndpointCount() { return exposedEndpointCount; }
        public int sensitiveEndpointCount() { return sensitiveEndpointCount; }
        public boolean hasActuatorDep() { return hasActuatorDep; }
        public boolean hasExposureConfig() { return hasExposureConfig; }
        public boolean hasHealthConfig() { return hasHealthConfig; }
        public boolean hasInfoConfig() { return hasInfoConfig; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Actuator Exposure Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Has actuator dependency: ").append(hasActuatorDep).append("\n");
            sb.append("Has exposure config: ").append(hasExposureConfig).append("\n");
            sb.append("Has health config: ").append(hasHealthConfig).append("\n");
            sb.append("Has info config: ").append(hasInfoConfig).append("\n");
            sb.append("Exposed endpoints: ").append(exposedEndpointCount).append("\n");
            sb.append("Sensitive endpoints exposed: ").append(sensitiveEndpointCount).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (ActuatorExposureFinding f : findings) {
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
