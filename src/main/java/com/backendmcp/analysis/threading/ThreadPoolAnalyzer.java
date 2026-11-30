package com.backendmcp.analysis.threading;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes thread pool configuration and usage in Spring Boot applications.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing custom TaskExecutor configuration</li>
 *   <li>Thread pools without queue bounds</li>
 *   <li>Default thread pool usage (no tuning)</li>
 *   <li>Missing thread name prefixes</li>
 *   <li>Unbounded thread pool risks</li>
 *   <li>Missing rejection policies</li>
 *   <li>@Async methods without custom executor</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class ThreadPoolAnalyzer {

    private static final Pattern TASK_EXECUTOR_BEAN =
        Pattern.compile("@Bean\\s+\\n?\\s*(public|private|protected)?\\s+.*TaskExecutor");
    private static final Pattern ASYNC_ANNOTATION =
        Pattern.compile("@Async");
    private static final Pattern THREAD_NAME_PREFIX =
        Pattern.compile("setThreadNamePrefix\\s*\\(");
    private static final Pattern QUEUE_CAPACITY =
        Pattern.compile("setQueueCapacity\\s*\\(\\s*\\d+\\s*\\)");
    private static final Pattern CORE_POOL_SIZE =
        Pattern.compile("setCorePoolSize\\s*\\(\\s*\\d+\\s*\\)");
    private static final Pattern MAX_POOL_SIZE =
        Pattern.compile("setMaxPoolSize\\s*\\(\\s*\\d+\\s*\\)");
    private static final Pattern REJECTION_HANDLER =
        Pattern.compile("setRejectedExecutionHandler\\s*\\(");
    private static final Pattern THREAD_POOL_TASK_EXECUTOR =
        Pattern.compile("ThreadPoolTaskExecutor");
    private static final Pattern DEFAULT_EXECUTOR_USAGE =
        Pattern.compile("@EnableAsync");

        public ThreadPoolAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public ThreadPoolAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<ThreadPoolFinding> findings = new ArrayList<>();
        AtomicInteger taskExecutorsFound = new AtomicInteger(0);
        AtomicInteger asyncMethodsWithoutExecutor = new AtomicInteger(0);
        AtomicInteger missingQueueBounds = new AtomicInteger(0);
        AtomicInteger missingThreadNamePrefix = new AtomicInteger(0);
        AtomicInteger missingRejectionPolicy = new AtomicInteger(0);
        AtomicInteger defaultPoolUsage = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        String content = Files.readString(file);
                        String filePath = file.toString();

                        // Detect TaskExecutor beans
                        Matcher teMatcher = TASK_EXECUTOR_BEAN.matcher(content);
                        while (teMatcher.find()) {
                            taskExecutorsFound.incrementAndGet();

                            // Check for thread name prefix
                            if (!THREAD_NAME_PREFIX.matcher(content).find()) {
                                missingThreadNamePrefix.incrementAndGet();
                                int lineNum = content.substring(0, teMatcher.start()).split("\n").length;
                                findings.add(new ThreadPoolFinding(
                                    "TP_NO_NAME_PREFIX",
                                    "Low",
                                    filePath,
                                    lineNum,
                                    "TaskExecutor bean without thread name prefix",
                                    "Set threadNamePrefix for easier debugging"
                                ));
                            }

                            // Check for queue capacity
                            if (!QUEUE_CAPACITY.matcher(content).find()) {
                                missingQueueBounds.incrementAndGet();
                                int lineNum = content.substring(0, teMatcher.start()).split("\n").length;
                                findings.add(new ThreadPoolFinding(
                                    "TP_NO_QUEUE_BOUND",
                                    "Medium",
                                    filePath,
                                    lineNum,
                                    "TaskExecutor without queue capacity bound",
                                    "Set queueCapacity to prevent unbounded queue growth"
                                ));
                            }

                            // Check for rejection handler
                            if (!REJECTION_HANDLER.matcher(content).find()) {
                                missingRejectionPolicy.incrementAndGet();
                                int lineNum = content.substring(0, teMatcher.start()).split("\n").length;
                                findings.add(new ThreadPoolFinding(
                                    "TP_NO_REJECTION_POLICY",
                                    "Medium",
                                    filePath,
                                    lineNum,
                                    "TaskExecutor without rejection handler",
                                    "Set rejectedExecutionHandler for overflow handling"
                                ));
                            }
                        }

                        // Detect @Async methods
                        Matcher asyncMatcher = ASYNC_ANNOTATION.matcher(content);
                        while (asyncMatcher.find()) {
                            if (!TASK_EXECUTOR_BEAN.matcher(content).find()) {
                                asyncMethodsWithoutExecutor.incrementAndGet();
                                int lineNum = content.substring(0, asyncMatcher.start()).split("\n").length;
                                findings.add(new ThreadPoolFinding(
                                    "ASYNC_NO_CUSTOM_EXECUTOR",
                                    "Low",
                                    filePath,
                                    lineNum,
                                    "@Async method without custom TaskExecutor",
                                    "Specify custom executor for @Async methods"
                                ));
                            }
                        }

                        // Check for default executor usage
                        if (DEFAULT_EXECUTOR_USAGE.matcher(content).find() &&
                            !TASK_EXECUTOR_BEAN.matcher(content).find()) {
                            defaultPoolUsage.incrementAndGet();
                            findings.add(new ThreadPoolFinding(
                                "TP_DEFAULT_POOL",
                                "Medium",
                                filePath,
                                1,
                                "@EnableAsync without custom TaskExecutor bean - using default pool",
                                "Configure a custom TaskExecutor bean for production workloads"
                            ));
                        }

                        // Check for core/max pool size configuration
                        if (THREAD_POOL_TASK_EXECUTOR.matcher(content).find()) {
                            if (!CORE_POOL_SIZE.matcher(content).find() ||
                                !MAX_POOL_SIZE.matcher(content).find()) {
                                findings.add(new ThreadPoolFinding(
                                    "TP_NO_POOL_SIZE_LIMITS",
                                    "Low",
                                    filePath,
                                    1,
                                    "ThreadPoolTaskExecutor without explicit pool size limits",
                                    "Set corePoolSize and maxPoolSize explicitly"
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

                List<ThreadPoolFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new ThreadPoolAnalysisResult(
            filteredFindings,
            taskExecutorsFound.get(),
            asyncMethodsWithoutExecutor.get(),
            missingQueueBounds.get(),
            missingThreadNamePrefix.get(),
            missingRejectionPolicy.get(),
            defaultPoolUsage.get()
        );
    }

    public static class ThreadPoolFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final int lineNumber;
        private final String description;
        private final String recommendation;

        public ThreadPoolFinding(String ruleId, String severity, String filePath,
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

    public static class ThreadPoolAnalysisResult {
        private final List<ThreadPoolFinding> findings;
        private final int taskExecutorsFound;
        private final int asyncMethodsWithoutExecutor;
        private final int missingQueueBounds;
        private final int missingThreadNamePrefix;
        private final int missingRejectionPolicy;
        private final int defaultPoolUsage;
        private final String schemaVersion;

                public ThreadPoolAnalysisResult(List<ThreadPoolFinding> findings,
                                        int taskExecutorsFound,
                                        int asyncMethodsWithoutExecutor,
                                        int missingQueueBounds,
                                        int missingThreadNamePrefix,
                                        int missingRejectionPolicy,
                                        int defaultPoolUsage) {
            this(findings, taskExecutorsFound, asyncMethodsWithoutExecutor, missingQueueBounds, missingThreadNamePrefix, missingRejectionPolicy, defaultPoolUsage, "2.0");
        }

        public ThreadPoolAnalysisResult(List<ThreadPoolFinding> findings,
                                        int taskExecutorsFound,
                                        int asyncMethodsWithoutExecutor,
                                        int missingQueueBounds,
                                        int missingThreadNamePrefix,
                                        int missingRejectionPolicy,
                                        int defaultPoolUsage, String schemaVersion) {
            this.findings = findings;
            this.taskExecutorsFound = taskExecutorsFound;
            this.asyncMethodsWithoutExecutor = asyncMethodsWithoutExecutor;
            this.missingQueueBounds = missingQueueBounds;
            this.missingThreadNamePrefix = missingThreadNamePrefix;
            this.missingRejectionPolicy = missingRejectionPolicy;
            this.defaultPoolUsage = defaultPoolUsage;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<ThreadPoolFinding> findings() { return findings; }
        public int totalFindings() { return findings.size(); }
        public int mediumCount() {
            return (int) findings.stream().filter(f -> "Medium".equals(f.severity())).count();
        }
        public int lowCount() {
            return (int) findings.stream().filter(f -> "Low".equals(f.severity())).count();
        }
        public int taskExecutorsFound() { return taskExecutorsFound; }
        public int asyncMethodsWithoutExecutor() { return asyncMethodsWithoutExecutor; }
        public int missingQueueBounds() { return missingQueueBounds; }
        public int missingThreadNamePrefix() { return missingThreadNamePrefix; }
        public int missingRejectionPolicy() { return missingRejectionPolicy; }
        public int defaultPoolUsage() { return defaultPoolUsage; }
        public boolean hasMedium() { return mediumCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Thread Pool Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("TaskExecutor beans found: ").append(taskExecutorsFound).append("\n");
            sb.append("@Async methods without custom executor: ").append(asyncMethodsWithoutExecutor).append("\n");
            sb.append("Missing queue bounds: ").append(missingQueueBounds).append("\n");
            sb.append("Missing thread name prefix: ").append(missingThreadNamePrefix).append("\n");
            sb.append("Missing rejection policy: ").append(missingRejectionPolicy).append("\n");
            sb.append("Default pool usage: ").append(defaultPoolUsage).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (ThreadPoolFinding f : findings) {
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
