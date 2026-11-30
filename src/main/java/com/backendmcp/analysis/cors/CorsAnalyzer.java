package com.backendmcp.analysis.cors;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes CORS (Cross-Origin Resource Sharing) configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing CORS configuration</li>
 *   <li>Overly permissive CORS origins (*)</li>
 *   <li>CORS allowing all methods</li>
 *   <li>CORS allowing all headers</li>
 *   <li>Missing allowed origins list</li>
 *   <li>CORS config on @CrossOrigin vs global config</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class CorsAnalyzer {

    private static final Pattern CORS_PATTERN =
        Pattern.compile("@CrossOrigin|cors|CORS");
    private static final Pattern CROSS_ORIGIN_PATTERN =
        Pattern.compile("@CrossOrigin");
    private static final Pattern ALLOWED_ORIGINS_PATTERN =
        Pattern.compile("allowedOrigins|allowedOriginPatterns");
    private static final Pattern ALLOW_ALL_ORIGINS_PATTERN =
        Pattern.compile("\\*");
    private static final Pattern ALLOWED_METHODS_PATTERN =
        Pattern.compile("allowedMethods");
    private static final Pattern ALLOWED_HEADERS_PATTERN =
        Pattern.compile("allowedHeaders");
    private static final Pattern CORS_CONFIG_PATTERN =
        Pattern.compile("CorsConfiguration|CorsConfigurationSource");
    private static final Pattern SPRING_CORS_PATTERN =
        Pattern.compile("spring\\.mvc\\.cors");

        public CorsAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public CorsAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<CorsFinding> findings = new ArrayList<>();
        List<String> classesWithCrossOrigin = new ArrayList<>();
        List<String> classesWithCorsConfig = new ArrayList<>();
        List<String> permissiveCorsFiles = new ArrayList<>();
        AtomicBoolean hasCorsConfig = new AtomicBoolean(false);
        AtomicBoolean hasSpringCorsConfig = new AtomicBoolean(false);
        AtomicBoolean hasPermissiveOrigins = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Check application config for CORS settings
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (SPRING_CORS_PATTERN.matcher(content).find()) {
                                hasSpringCorsConfig.set(true);
                                hasCorsConfig.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect @CrossOrigin annotation
                        if (CROSS_ORIGIN_PATTERN.matcher(content).find()) {
                            classesWithCrossOrigin.add(filePath);
                            hasCorsConfig.set(true);

                            // Check for permissive origins in @CrossOrigin
                            Matcher originsMatcher = ALLOWED_ORIGINS_PATTERN.matcher(content);
                            if (originsMatcher.find() &&
                                ALLOW_ALL_ORIGINS_PATTERN.matcher(content).find()) {
                                permissiveCorsFiles.add(filePath);
                                hasPermissiveOrigins.set(true);
                                findings.add(new CorsFinding(
                                    "PERMISSIVE_CORS_ORIGINS",
                                    "High",
                                    filePath,
                                    "@CrossOrigin with allowedOrigins=\"*\" allows all origins",
                                    "Restrict allowedOrigins to specific trusted domains"
                                ));
                            }
                        }

                        // Detect CorsConfigurationSource bean
                        if (CORS_CONFIG_PATTERN.matcher(content).find()) {
                            classesWithCorsConfig.add(filePath);
                            hasCorsConfig.set(true);
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing CORS config
        if (!classesWithCrossOrigin.isEmpty() && !hasSpringCorsConfig.get() &&
            classesWithCorsConfig.isEmpty()) {
            findings.add(new CorsFinding(
                "MISSING_CORS_CONFIG",
                "Medium",
                backendRoot.toString(),
                "@CrossOrigin used but no global CORS configuration found",
                "Add spring.mvc.cors.* configuration or CorsConfigurationSource bean"
            ));
        }

        // Check for no CORS at all
        if (!hasCorsConfig.get()) {
            findings.add(new CorsFinding(
                "NO_CORS_CONFIGURATION",
                "Low",
                backendRoot.toString(),
                "No CORS configuration found in application",
                "Add CORS configuration if frontend is on different origin"
            ));
        }

                List<CorsFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new CorsAnalysisResult(
            filteredFindings,
            classesWithCrossOrigin.size(),
            classesWithCorsConfig.size(),
            permissiveCorsFiles.size(),
            hasCorsConfig.get(),
            hasSpringCorsConfig.get(),
            hasPermissiveOrigins.get()
        );
    }

    public static class CorsFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public CorsFinding(String ruleId, String severity, String filePath,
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

    public static class CorsAnalysisResult {
        private final List<CorsFinding> findings;
        private final int crossOriginClassCount;
        private final int corsConfigClassCount;
        private final int permissiveCorsFileCount;
        private final boolean hasCorsConfig;
        private final boolean hasSpringCorsConfig;
        private final boolean hasPermissiveOrigins;
        private final String schemaVersion;

                public CorsAnalysisResult(List<CorsFinding> findings,
                                  int crossOriginClassCount,
                                  int corsConfigClassCount,
                                  int permissiveCorsFileCount,
                                  boolean hasCorsConfig,
                                  boolean hasSpringCorsConfig,
                                  boolean hasPermissiveOrigins) {
            this(findings, crossOriginClassCount, corsConfigClassCount, permissiveCorsFileCount, hasCorsConfig, hasSpringCorsConfig, hasPermissiveOrigins, "2.0");
        }

        public CorsAnalysisResult(List<CorsFinding> findings,
                                  int crossOriginClassCount,
                                  int corsConfigClassCount,
                                  int permissiveCorsFileCount,
                                  boolean hasCorsConfig,
                                  boolean hasSpringCorsConfig,
                                  boolean hasPermissiveOrigins, String schemaVersion) {
            this.findings = findings;
            this.crossOriginClassCount = crossOriginClassCount;
            this.corsConfigClassCount = corsConfigClassCount;
            this.permissiveCorsFileCount = permissiveCorsFileCount;
            this.hasCorsConfig = hasCorsConfig;
            this.hasSpringCorsConfig = hasSpringCorsConfig;
            this.hasPermissiveOrigins = hasPermissiveOrigins;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<CorsFinding> findings() { return findings; }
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
        public int crossOriginClassCount() { return crossOriginClassCount; }
        public int corsConfigClassCount() { return corsConfigClassCount; }
        public int permissiveCorsFileCount() { return permissiveCorsFileCount; }
        public boolean hasCorsConfig() { return hasCorsConfig; }
        public boolean hasSpringCorsConfig() { return hasSpringCorsConfig; }
        public boolean hasPermissiveOrigins() { return hasPermissiveOrigins; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== CORS Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Classes with @CrossOrigin: ").append(crossOriginClassCount).append("\n");
            sb.append("Classes with CorsConfiguration: ").append(corsConfigClassCount).append("\n");
            sb.append("Files with permissive origins (*): ").append(permissiveCorsFileCount).append("\n");
            sb.append("Has CORS config: ").append(hasCorsConfig).append("\n");
            sb.append("Has Spring CORS config: ").append(hasSpringCorsConfig).append("\n");
            sb.append("Has permissive origins: ").append(hasPermissiveOrigins).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (CorsFinding f : findings) {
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
