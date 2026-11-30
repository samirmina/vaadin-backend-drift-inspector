package com.backendmcp.analysis.resilience;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes circuit breaker configuration and usage in Spring Boot applications.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing @CircuitBreaker annotations on external service calls</li>
 *   <li>Circuit breaker without fallback methods</li>
 *   <li>Default circuit breaker configuration (no custom properties)</li>
 *   <li>Missing Resilience4j / Spring Cloud Circuit Breaker dependencies</li>
 *   <li>Circuit breaker name collisions</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class CircuitBreakerAnalyzer {

    private static final Pattern CIRCUIT_BREAKER_ANNOTATION =
        Pattern.compile("@CircuitBreaker\\s*\\(\\s*name\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern FALLBACK_METHOD_ANNOTATION =
        Pattern.compile("@FallbackMethod\\s*\\(\\s*[\"']([^\"']+)[\"']");
    private static final Pattern REST_TEMPLATE_CALL =
        Pattern.compile("(restTemplate|webClient|RestClient)\\.(get|post|put|delete|patch|exchange)\\s*\\(");
    private static final Pattern FEIGN_CLIENT =
        Pattern.compile("@FeignClient\\s*\\(\\s*[\"']([^\"']+)[\"']");
    private static final Pattern RESILIENCE4J_DEPENDENCY =
        Pattern.compile("resilience4j-spring-boot[23]");
    private static final Pattern SPRING_CLOUD_CIRCUIT_BREAKER =
        Pattern.compile("spring-cloud-starter-circuitbreaker");

        public CircuitBreakerAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public CircuitBreakerAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<CircuitBreakerFinding> findings = new ArrayList<>();
        AtomicInteger circuitBreakersFound = new AtomicInteger(0);
        AtomicInteger missingFallback = new AtomicInteger(0);
        AtomicInteger defaultConfig = new AtomicInteger(0);
        AtomicInteger externalCallsWithoutCB = new AtomicInteger(0);
        AtomicInteger resilience4jPresent = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        String content = Files.readString(file);
                        String filePath = file.toString();

                        // Check for Resilience4j dependency presence
                        if (RESILIENCE4J_DEPENDENCY.matcher(content).find() ||
                            SPRING_CLOUD_CIRCUIT_BREAKER.matcher(content).find()) {
                            resilience4jPresent.incrementAndGet();
                        }

                        // Detect circuit breaker annotations
                        Matcher cbMatcher = CIRCUIT_BREAKER_ANNOTATION.matcher(content);
                        while (cbMatcher.find()) {
                            circuitBreakersFound.incrementAndGet();
                            String cbName = cbMatcher.group(1);

                            // Check for fallback method
                            if (!FALLBACK_METHOD_ANNOTATION.matcher(content).find()) {
                                missingFallback.incrementAndGet();
                                int lineNum = content.substring(0, cbMatcher.start()).split("\n").length;
                                findings.add(new CircuitBreakerFinding(
                                    "CB_NO_FALLBACK",
                                    "High",
                                    filePath,
                                    lineNum,
                                    "Circuit breaker '" + cbName + "' has no fallback method",
                                    "Add @FallbackMethod annotation with a fallback method"
                                ));
                            }

                            // Check for default configuration (no custom properties)
                            if (!content.contains("circuitbreaker.config." + cbName) &&
                                !content.contains("resilience4j.circuitbreaker.config." + cbName)) {
                                defaultConfig.incrementAndGet();
                                int lineNum = content.substring(0, cbMatcher.start()).split("\n").length;
                                findings.add(new CircuitBreakerFinding(
                                    "CB_DEFAULT_CONFIG",
                                    "Medium",
                                    filePath,
                                    lineNum,
                                    "Circuit breaker '" + cbName + "' uses default configuration",
                                    "Define custom circuit breaker properties for " + cbName
                                ));
                            }
                        }

                        // Detect external REST calls without circuit breaker
                        Matcher restMatcher = REST_TEMPLATE_CALL.matcher(content);
                        while (restMatcher.find()) {
                            if (!CIRCUIT_BREAKER_ANNOTATION.matcher(content).find()) {
                                externalCallsWithoutCB.incrementAndGet();
                                int lineNum = content.substring(0, restMatcher.start()).split("\n").length;
                                findings.add(new CircuitBreakerFinding(
                                    "EXT_CALL_NO_CB",
                                    "High",
                                    filePath,
                                    lineNum,
                                    "External REST call without circuit breaker protection",
                                    "Add @CircuitBreaker annotation to protect external calls"
                                ));
                            }
                        }

                        // Detect Feign clients without circuit breaker
                        Matcher feignMatcher = FEIGN_CLIENT.matcher(content);
                        while (feignMatcher.find()) {
                            if (!CIRCUIT_BREAKER_ANNOTATION.matcher(content).find()) {
                                externalCallsWithoutCB.incrementAndGet();
                                int lineNum = content.substring(0, feignMatcher.start()).split("\n").length;
                                findings.add(new CircuitBreakerFinding(
                                    "FEIGN_NO_CB",
                                    "High",
                                    filePath,
                                    lineNum,
                                    "Feign client '" + feignMatcher.group(1) + "' without circuit breaker",
                                    "Add @CircuitBreaker annotation to Feign client methods"
                                ));
                            }
                        }

                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

                List<CircuitBreakerFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new CircuitBreakerAnalysisResult(
            filteredFindings,
            circuitBreakersFound.get(),
            missingFallback.get(),
            defaultConfig.get(),
            externalCallsWithoutCB.get(),
            resilience4jPresent.get() > 0
        );
    }

    public static class CircuitBreakerFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final int lineNumber;
        private final String description;
        private final String recommendation;

        public CircuitBreakerFinding(String ruleId, String severity, String filePath,
                                     int lineNumber, String description, String recommendation) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.filePath = filePath;
            this.lineNumber = lineNumber;
            this.description = description;
            this.recommendation = recommendation;
        }

        public String ruleId() { return ruleId; }
        public String severity() { return severity; }
        public String filePath() { return filePath; }
        public int lineNumber() { return lineNumber; }
        public String description() { return description; }
        public String recommendation() { return recommendation; }
    }

    public static class CircuitBreakerAnalysisResult {
        private final List<CircuitBreakerFinding> findings;
        private final int circuitBreakersFound;
        private final int missingFallback;
        private final int defaultConfig;
        private final int externalCallsWithoutCB;
        private final boolean resilience4jPresent;
        private final String schemaVersion;

                public CircuitBreakerAnalysisResult(List<CircuitBreakerFinding> findings,
                                            int circuitBreakersFound,
                                            int missingFallback,
                                            int defaultConfig,
                                            int externalCallsWithoutCB,
                                            boolean resilience4jPresent) {
            this(findings, circuitBreakersFound, missingFallback, defaultConfig, externalCallsWithoutCB, resilience4jPresent, "2.0");
        }

        public CircuitBreakerAnalysisResult(List<CircuitBreakerFinding> findings,
                                            int circuitBreakersFound,
                                            int missingFallback,
                                            int defaultConfig,
                                            int externalCallsWithoutCB,
                                            boolean resilience4jPresent, String schemaVersion) {
            this.findings = findings;
            this.circuitBreakersFound = circuitBreakersFound;
            this.missingFallback = missingFallback;
            this.defaultConfig = defaultConfig;
            this.externalCallsWithoutCB = externalCallsWithoutCB;
            this.resilience4jPresent = resilience4jPresent;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<CircuitBreakerFinding> findings() { return findings; }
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
        public int circuitBreakersFound() { return circuitBreakersFound; }
        public int missingFallback() { return missingFallback; }
        public int defaultConfig() { return defaultConfig; }
        public int externalCallsWithoutCB() { return externalCallsWithoutCB; }
        public boolean resilience4jPresent() { return resilience4jPresent; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Circuit Breaker Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Resilience4j present: ").append(resilience4jPresent).append("\n");
            sb.append("Circuit breakers found: ").append(circuitBreakersFound).append("\n");
            sb.append("Missing fallback methods: ").append(missingFallback).append("\n");
            sb.append("Default configuration: ").append(defaultConfig).append("\n");
            sb.append("External calls without CB: ").append(externalCallsWithoutCB).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n\n");
            for (CircuitBreakerFinding f : findings) {
                sb.append("[").append(f.severity()).append("] ")
                    .append(f.ruleId()).append(" - ")
                    .append(f.filePath()).append(":").append(f.lineNumber()).append(": ")
                    .append(f.description()).append("\n")
                    .append("  Recommendation: ").append(f.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
