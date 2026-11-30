package com.backendmcp.analysis.ratelimit;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes rate limiting and circuit breaker configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing rate limiter configuration on external HTTP calls</li>
 *   <li>Missing circuit breaker on downstream service calls</li>
 *   <li>RestTemplate/WebClient without resilience patterns</li>
 *   <li>Missing Resilience4j or Bucket4j dependencies</li>
 *   <li>Controllers without rate limiting protection</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class RateLimitingAnalyzer {

    private static final Pattern REST_TEMPLATE_PATTERN =
        Pattern.compile("RestTemplate");
    private static final Pattern WEB_CLIENT_PATTERN =
        Pattern.compile("WebClient");
    private static final Pattern RESILIENCE4J_PATTERN =
        Pattern.compile("@CircuitBreaker|@RateLimiter|@Retry|@TimeLimiter|@Bulkhead");
    private static final Pattern BUCKET4J_PATTERN =
        Pattern.compile("Bucket4j|RateLimiter|TokenBucket");
    private static final Pattern REQUEST_MAPPING_PATTERN =
        Pattern.compile("@(GetMapping|PostMapping|PutMapping|DeleteMapping|PatchMapping|RequestMapping)");
    private static final Pattern RESILIENCE4J_DEP_PATTERN =
        Pattern.compile("resilience4j");
    private static final Pattern BUCKET4J_DEP_PATTERN =
        Pattern.compile("bucket4j");
    private static final Pattern CONFIG_RESILIENCE_PATTERN =
        Pattern.compile("resilience4j\\.(circuitbreaker|ratelimiter|retry|timelimiter|bulkhead)");

        public RateLimitingAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public RateLimitingAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<RateLimitingFinding> findings = new ArrayList<>();
        List<String> classesWithRestTemplate = new ArrayList<>();
        List<String> classesWithWebClient = new ArrayList<>();
        List<String> classesWithResilience4j = new ArrayList<>();
        List<String> controllerClasses = new ArrayList<>();
        List<String> controllersWithoutProtection = new ArrayList<>();
        AtomicBoolean hasResilience4jDep = new AtomicBoolean(false);
        AtomicBoolean hasBucket4jDep = new AtomicBoolean(false);
        AtomicBoolean hasResilienceConfig = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Check pom.xml/build.gradle for dependencies
                    if (fileName.equals("pom.xml") || fileName.equals("build.gradle") ||
                        fileName.equals("build.gradle.kts")) {
                        try {
                            String content = Files.readString(file);
                            if (RESILIENCE4J_DEP_PATTERN.matcher(content).find()) {
                                hasResilience4jDep.set(true);
                            }
                            if (BUCKET4J_DEP_PATTERN.matcher(content).find()) {
                                hasBucket4jDep.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    // Check application config for resilience4j settings
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (CONFIG_RESILIENCE_PATTERN.matcher(content).find()) {
                                hasResilienceConfig.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect RestTemplate usage
                        if (REST_TEMPLATE_PATTERN.matcher(content).find()) {
                            classesWithRestTemplate.add(filePath);
                        }

                        // Detect WebClient usage
                        if (WEB_CLIENT_PATTERN.matcher(content).find()) {
                            classesWithWebClient.add(filePath);
                        }

                        // Detect Resilience4j annotations
                        if (RESILIENCE4J_PATTERN.matcher(content).find()) {
                            classesWithResilience4j.add(filePath);
                        }

                        // Detect controller classes
                        if (REQUEST_MAPPING_PATTERN.matcher(content).find()) {
                            controllerClasses.add(filePath);

                            // Check if controller has any resilience protection
                            if (!RESILIENCE4J_PATTERN.matcher(content).find() &&
                                !BUCKET4J_PATTERN.matcher(content).find()) {
                                controllersWithoutProtection.add(filePath);
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for HTTP clients without resilience
        int httpClientCount = classesWithRestTemplate.size() + classesWithWebClient.size();
        if (httpClientCount > 0 && classesWithResilience4j.isEmpty() && !hasBucket4jDep.get()) {
            findings.add(new RateLimitingFinding(
                "HTTP_CLIENT_WITHOUT_RESILIENCE",
                "High",
                backendRoot.toString(),
                httpClientCount + " class(es) use RestTemplate/WebClient without resilience patterns",
                "Add Resilience4j @CircuitBreaker, @RateLimiter, or Bucket4j protection"
            ));
        }

        // Check for controllers without protection
        if (!controllerClasses.isEmpty() && controllersWithoutProtection.size() == controllerClasses.size()) {
            findings.add(new RateLimitingFinding(
                "CONTROLLERS_WITHOUT_RATE_LIMITING",
                "Medium",
                backendRoot.toString(),
                "All " + controllerClasses.size() + " controller(s) lack rate limiting protection",
                "Add @RateLimiter or Resilience4j circuit breaker to controller endpoints"
            ));
        }

        // Check for missing resilience4j dependency when resilience annotations used
        if (!classesWithResilience4j.isEmpty() && !hasResilience4jDep.get() && !hasBucket4jDep.get()) {
            findings.add(new RateLimitingFinding(
                "RESILIENCE_ANNOTATIONS_WITHOUT_DEPENDENCY",
                "High",
                backendRoot.toString(),
                "Resilience4j annotations used but no resilience4j dependency found",
                "Add resilience4j-spring-boot2 or resilience4j-spring-boot3 dependency"
            ));
        }

        // Check for missing resilience config
        if (hasResilience4jDep.get() && !hasResilienceConfig.get()) {
            findings.add(new RateLimitingFinding(
                "MISSING_RESILIENCE_CONFIG",
                "Low",
                backendRoot.toString(),
                "Resilience4j dependency present but no resilience configuration in application.properties",
                "Add resilience4j.circuitbreaker, resilience4j.ratelimiter configs"
            ));
        }

                List<RateLimitingFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new RateLimitingAnalysisResult(
            filteredFindings,
            classesWithRestTemplate.size(),
            classesWithWebClient.size(),
            classesWithResilience4j.size(),
            controllerClasses.size(),
            controllersWithoutProtection.size(),
            hasResilience4jDep.get(),
            hasBucket4jDep.get(),
            hasResilienceConfig.get()
        );
    }

    public static class RateLimitingFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public RateLimitingFinding(String ruleId, String severity, String filePath,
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

    public static class RateLimitingAnalysisResult {
        private final List<RateLimitingFinding> findings;
        private final int restTemplateCount;
        private final int webClientCount;
        private final int resilience4jClassCount;
        private final int controllerCount;
        private final int controllersWithoutProtectionCount;
        private final boolean hasResilience4jDep;
        private final boolean hasBucket4jDep;
        private final boolean hasResilienceConfig;
        private final String schemaVersion;

                public RateLimitingAnalysisResult(List<RateLimitingFinding> findings,
                                          int restTemplateCount,
                                          int webClientCount,
                                          int resilience4jClassCount,
                                          int controllerCount,
                                          int controllersWithoutProtectionCount,
                                          boolean hasResilience4jDep,
                                          boolean hasBucket4jDep,
                                          boolean hasResilienceConfig) {
            this(findings, restTemplateCount, webClientCount, resilience4jClassCount, controllerCount, controllersWithoutProtectionCount, hasResilience4jDep, hasBucket4jDep, hasResilienceConfig, "2.0");
        }

        public RateLimitingAnalysisResult(List<RateLimitingFinding> findings,
                                          int restTemplateCount,
                                          int webClientCount,
                                          int resilience4jClassCount,
                                          int controllerCount,
                                          int controllersWithoutProtectionCount,
                                          boolean hasResilience4jDep,
                                          boolean hasBucket4jDep,
                                          boolean hasResilienceConfig, String schemaVersion) {
            this.findings = findings;
            this.restTemplateCount = restTemplateCount;
            this.webClientCount = webClientCount;
            this.resilience4jClassCount = resilience4jClassCount;
            this.controllerCount = controllerCount;
            this.controllersWithoutProtectionCount = controllersWithoutProtectionCount;
            this.hasResilience4jDep = hasResilience4jDep;
            this.hasBucket4jDep = hasBucket4jDep;
            this.hasResilienceConfig = hasResilienceConfig;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<RateLimitingFinding> findings() { return findings; }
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
        public int restTemplateCount() { return restTemplateCount; }
        public int webClientCount() { return webClientCount; }
        public int resilience4jClassCount() { return resilience4jClassCount; }
        public int controllerCount() { return controllerCount; }
        public int controllersWithoutProtectionCount() { return controllersWithoutProtectionCount; }
        public boolean hasResilience4jDep() { return hasResilience4jDep; }
        public boolean hasBucket4jDep() { return hasBucket4jDep; }
        public boolean hasResilienceConfig() { return hasResilienceConfig; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Rate Limiting Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("RestTemplate classes: ").append(restTemplateCount).append("\n");
            sb.append("WebClient classes: ").append(webClientCount).append("\n");
            sb.append("Classes with Resilience4j: ").append(resilience4jClassCount).append("\n");
            sb.append("Controllers: ").append(controllerCount).append("\n");
            sb.append("Controllers without protection: ").append(controllersWithoutProtectionCount).append("\n");
            sb.append("Has resilience4j dependency: ").append(hasResilience4jDep).append("\n");
            sb.append("Has bucket4j dependency: ").append(hasBucket4jDep).append("\n");
            sb.append("Has resilience config: ").append(hasResilienceConfig).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (RateLimitingFinding f : findings) {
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
