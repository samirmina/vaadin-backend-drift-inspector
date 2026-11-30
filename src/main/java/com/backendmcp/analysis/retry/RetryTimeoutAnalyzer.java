package com.backendmcp.analysis.retry;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes retry and timeout configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing @Retryable on external service calls</li>
 *   <li>Missing @Timeout on HTTP clients</li>
 *   <li>Missing backoff configuration</li>
 *   <li>Missing max attempts configuration</li>
 *   <li>RestTemplate/WebClient without timeout settings</li>
 *   <li>Circuit breaker without retry</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class RetryTimeoutAnalyzer {

    private static final Pattern RETRYABLE_PATTERN =
        Pattern.compile("@Retryable");
    private static final Pattern TIMEOUT_PATTERN =
        Pattern.compile("@Timeout|setConnectTimeout|setReadTimeout|connectionTimeout|readTimeout");
    private static final Pattern BACKOFF_PATTERN =
        Pattern.compile("@Backoff|backoff|Backoff");
    private static final Pattern MAX_ATTEMPTS_PATTERN =
        Pattern.compile("maxAttempts|max-attempts");
    private static final Pattern REST_TEMPLATE_PATTERN =
        Pattern.compile("RestTemplate");
    private static final Pattern WEB_CLIENT_PATTERN =
        Pattern.compile("WebClient");
    private static final Pattern CIRCUIT_BREAKER_PATTERN =
        Pattern.compile("@CircuitBreaker|CircuitBreaker");

        public RetryTimeoutAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public RetryTimeoutAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<RetryTimeoutFinding> findings = new ArrayList<>();
        List<String> classesWithRestTemplate = new ArrayList<>();
        List<String> classesWithWebClient = new ArrayList<>();
        List<String> classesWithRetryable = new ArrayList<>();
        List<String> classesWithTimeout = new ArrayList<>();
        List<String> classesWithCircuitBreaker = new ArrayList<>();
        AtomicBoolean hasBackoffConfig = new AtomicBoolean(false);
        AtomicBoolean hasMaxAttemptsConfig = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect RestTemplate usage
                        if (REST_TEMPLATE_PATTERN.matcher(content).find()) {
                            classesWithRestTemplate.add(filePath);
                        }

                        // Detect WebClient usage
                        if (WEB_CLIENT_PATTERN.matcher(content).find()) {
                            classesWithWebClient.add(filePath);
                        }

                        // Detect @Retryable
                        if (RETRYABLE_PATTERN.matcher(content).find()) {
                            classesWithRetryable.add(filePath);

                            // Check for backoff config
                            if (BACKOFF_PATTERN.matcher(content).find()) {
                                hasBackoffConfig.set(true);
                            }

                            // Check for max attempts
                            if (MAX_ATTEMPTS_PATTERN.matcher(content).find()) {
                                hasMaxAttemptsConfig.set(true);
                            }
                        }

                        // Detect timeout settings
                        if (TIMEOUT_PATTERN.matcher(content).find()) {
                            classesWithTimeout.add(filePath);
                        }

                        // Detect circuit breaker
                        if (CIRCUIT_BREAKER_PATTERN.matcher(content).find()) {
                            classesWithCircuitBreaker.add(filePath);
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for HTTP clients without timeout
        int httpClientCount = classesWithRestTemplate.size() + classesWithWebClient.size();
        if (httpClientCount > 0 && classesWithTimeout.isEmpty()) {
            findings.add(new RetryTimeoutFinding(
                "HTTP_CLIENT_WITHOUT_TIMEOUT",
                "High",
                backendRoot.toString(),
                httpClientCount + " class(es) use RestTemplate/WebClient without timeout settings",
                "Set connect and read timeouts to prevent hanging requests"
            ));
        }

        // Check for circuit breaker without retry
        if (!classesWithCircuitBreaker.isEmpty() && classesWithRetryable.isEmpty()) {
            findings.add(new RetryTimeoutFinding(
                "CIRCUIT_BREAKER_WITHOUT_RETRY",
                "Medium",
                backendRoot.toString(),
                "Circuit breaker used without @Retryable for transient failure recovery",
                "Add @Retryable with backoff for transient error handling"
            ));
        }

        // Check for missing backoff config
        if (!classesWithRetryable.isEmpty() && !hasBackoffConfig.get()) {
            findings.add(new RetryTimeoutFinding(
                "MISSING_BACKOFF_CONFIG",
                "Low",
                backendRoot.toString(),
                "@Retryable used without @Backoff configuration",
                "Add @Backoff with delay and multiplier for retry backoff"
            ));
        }

        // Check for missing max attempts
        if (!classesWithRetryable.isEmpty() && !hasMaxAttemptsConfig.get()) {
            findings.add(new RetryTimeoutFinding(
                "MISSING_MAX_ATTEMPTS",
                "Low",
                backendRoot.toString(),
                "@Retryable used without maxAttempts configuration",
                "Set maxAttempts to limit retry count"
            ));
        }

                List<RetryTimeoutFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new RetryTimeoutAnalysisResult(
            filteredFindings,
            classesWithRestTemplate.size(),
            classesWithWebClient.size(),
            classesWithRetryable.size(),
            classesWithTimeout.size(),
            classesWithCircuitBreaker.size(),
            hasBackoffConfig.get(),
            hasMaxAttemptsConfig.get()
        );
    }

    public static class RetryTimeoutFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public RetryTimeoutFinding(String ruleId, String severity, String filePath,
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

    public static class RetryTimeoutAnalysisResult {
        private final List<RetryTimeoutFinding> findings;
        private final int restTemplateCount;
        private final int webClientCount;
        private final int retryableCount;
        private final int timeoutCount;
        private final int circuitBreakerCount;
        private final boolean hasBackoffConfig;
        private final boolean hasMaxAttemptsConfig;
        private final String schemaVersion;

                public RetryTimeoutAnalysisResult(List<RetryTimeoutFinding> findings,
                                          int restTemplateCount,
                                          int webClientCount,
                                          int retryableCount,
                                          int timeoutCount,
                                          int circuitBreakerCount,
                                          boolean hasBackoffConfig,
                                          boolean hasMaxAttemptsConfig) {
            this(findings, restTemplateCount, webClientCount, retryableCount, timeoutCount, circuitBreakerCount, hasBackoffConfig, hasMaxAttemptsConfig, "2.0");
        }

        public RetryTimeoutAnalysisResult(List<RetryTimeoutFinding> findings,
                                          int restTemplateCount,
                                          int webClientCount,
                                          int retryableCount,
                                          int timeoutCount,
                                          int circuitBreakerCount,
                                          boolean hasBackoffConfig,
                                          boolean hasMaxAttemptsConfig, String schemaVersion) {
            this.findings = findings;
            this.restTemplateCount = restTemplateCount;
            this.webClientCount = webClientCount;
            this.retryableCount = retryableCount;
            this.timeoutCount = timeoutCount;
            this.circuitBreakerCount = circuitBreakerCount;
            this.hasBackoffConfig = hasBackoffConfig;
            this.hasMaxAttemptsConfig = hasMaxAttemptsConfig;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<RetryTimeoutFinding> findings() { return findings; }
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
        public int retryableCount() { return retryableCount; }
        public int timeoutCount() { return timeoutCount; }
        public int circuitBreakerCount() { return circuitBreakerCount; }
        public boolean hasBackoffConfig() { return hasBackoffConfig; }
        public boolean hasMaxAttemptsConfig() { return hasMaxAttemptsConfig; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Retry/Timeout Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("RestTemplate classes: ").append(restTemplateCount).append("\n");
            sb.append("WebClient classes: ").append(webClientCount).append("\n");
            sb.append("@Retryable classes: ").append(retryableCount).append("\n");
            sb.append("Classes with timeout: ").append(timeoutCount).append("\n");
            sb.append("Circuit breaker classes: ").append(circuitBreakerCount).append("\n");
            sb.append("Has backoff config: ").append(hasBackoffConfig).append("\n");
            sb.append("Has max attempts config: ").append(hasMaxAttemptsConfig).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (RetryTimeoutFinding f : findings) {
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
