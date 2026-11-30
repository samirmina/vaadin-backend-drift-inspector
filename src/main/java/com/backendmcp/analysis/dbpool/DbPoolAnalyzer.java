package com.backendmcp.analysis.dbpool;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes database connection pool configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing HikariCP configuration</li>
 *   <li>Pool size too small/large for workload</li>
 *   <li>Missing connection timeout settings</li>
 *   <li>Missing leak detection threshold</li>
 *   <li>Missing validation query</li>
 *   <li>Missing idle timeout configuration</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class DbPoolAnalyzer {

    private static final Pattern HIKARI_PATTERN =
        Pattern.compile("HikariDataSource|HikariConfig");
    private static final Pattern DATASOURCE_PATTERN =
        Pattern.compile("spring\\.datasource");
    private static final Pattern MAX_POOL_SIZE_PATTERN =
        Pattern.compile("maximum-pool-size|maximumPoolSize");
    private static final Pattern CONNECTION_TIMEOUT_PATTERN =
        Pattern.compile("connection-timeout|connectionTimeout");
    private static final Pattern LEAK_DETECTION_PATTERN =
        Pattern.compile("leak-detection-threshold|leakDetectionThreshold");
    private static final Pattern VALIDATION_QUERY_PATTERN =
        Pattern.compile("validation-query|validationQuery");
    private static final Pattern IDLE_TIMEOUT_PATTERN =
        Pattern.compile("idle-timeout|idleTimeout");
    private static final Pattern MIN_IDLE_PATTERN =
        Pattern.compile("min-idle|minIdle");

        public DbPoolAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public DbPoolAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<DbPoolFinding> findings = new ArrayList<>();
        List<String> datasourceConfigFiles = new ArrayList<>();
        List<String> hikariConfigClasses = new ArrayList<>();
        AtomicBoolean hasHikariConfig = new AtomicBoolean(false);
        AtomicBoolean hasDatasourceConfig = new AtomicBoolean(false);
        AtomicBoolean hasMaxPoolSize = new AtomicBoolean(false);
        AtomicBoolean hasConnectionTimeout = new AtomicBoolean(false);
        AtomicBoolean hasLeakDetection = new AtomicBoolean(false);
        AtomicBoolean hasValidationQuery = new AtomicBoolean(false);
        AtomicBoolean hasIdleTimeout = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Check pom.xml/build.gradle for HikariCP dependency
                    if (fileName.equals("pom.xml") || fileName.equals("build.gradle") ||
                        fileName.equals("build.gradle.kts")) {
                        try {
                            String content = Files.readString(file);
                            if (content.contains("HikariCP") ||
                                content.contains("com.zaxxer")) {
                                hasHikariConfig.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    // Check application config for datasource settings
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (DATASOURCE_PATTERN.matcher(content).find()) {
                                hasDatasourceConfig.set(true);
                                datasourceConfigFiles.add(filePath);
                            }
                            if (MAX_POOL_SIZE_PATTERN.matcher(content).find()) {
                                hasMaxPoolSize.set(true);
                            }
                            if (CONNECTION_TIMEOUT_PATTERN.matcher(content).find()) {
                                hasConnectionTimeout.set(true);
                            }
                            if (LEAK_DETECTION_PATTERN.matcher(content).find()) {
                                hasLeakDetection.set(true);
                            }
                            if (VALIDATION_QUERY_PATTERN.matcher(content).find()) {
                                hasValidationQuery.set(true);
                            }
                            if (IDLE_TIMEOUT_PATTERN.matcher(content).find()) {
                                hasIdleTimeout.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect HikariConfig/HikariDataSource classes
                        if (HIKARI_PATTERN.matcher(content).find()) {
                            hikariConfigClasses.add(filePath);
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing datasource config
        if (hasHikariConfig.get() && !hasDatasourceConfig.get()) {
            findings.add(new DbPoolFinding(
                "MISSING_DATASOURCE_CONFIG",
                "High",
                backendRoot.toString(),
                "HikariCP dependency present but no spring.datasource configuration",
                "Add spring.datasource.url, username, password to application.properties"
            ));
        }

        // Check for missing max pool size
        if (hasDatasourceConfig.get() && !hasMaxPoolSize.get()) {
            findings.add(new DbPoolFinding(
                "MISSING_MAX_POOL_SIZE",
                "Medium",
                backendRoot.toString(),
                "No maximum-pool-size configured; defaults may be too high/low",
                "Set spring.datasource.hikari.maximum-pool-size based on workload"
            ));
        }

        // Check for missing connection timeout
        if (hasDatasourceConfig.get() && !hasConnectionTimeout.get()) {
            findings.add(new DbPoolFinding(
                "MISSING_CONNECTION_TIMEOUT",
                "Medium",
                backendRoot.toString(),
                "No connection-timeout configured",
                "Set spring.datasource.hikari.connection-timeout"
            ));
        }

        // Check for missing leak detection
        if (hasDatasourceConfig.get() && !hasLeakDetection.get()) {
            findings.add(new DbPoolFinding(
                "MISSING_LEAK_DETECTION",
                "Low",
                backendRoot.toString(),
                "No leak-detection-threshold configured",
                "Set spring.datasource.hikari.leak-detection-threshold to detect connection leaks"
            ));
        }

        // Check for missing validation query
        if (hasDatasourceConfig.get() && !hasValidationQuery.get()) {
            findings.add(new DbPoolFinding(
                "MISSING_VALIDATION_QUERY",
                "Low",
                backendRoot.toString(),
                "No validation-query configured",
                "Set spring.datasource.hikari.connection-test-query for connection validation"
            ));
        }

        // Check for missing idle timeout
        if (hasDatasourceConfig.get() && !hasIdleTimeout.get()) {
            findings.add(new DbPoolFinding(
                "MISSING_IDLE_TIMEOUT",
                "Low",
                backendRoot.toString(),
                "No idle-timeout configured",
                "Set spring.datasource.hikari.idle-timeout for connection cleanup"
            ));
        }

                List<DbPoolFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new DbPoolAnalysisResult(
            filteredFindings,
            datasourceConfigFiles.size(),
            hikariConfigClasses.size(),
            hasHikariConfig.get(),
            hasDatasourceConfig.get(),
            hasMaxPoolSize.get(),
            hasConnectionTimeout.get(),
            hasLeakDetection.get(),
            hasValidationQuery.get(),
            hasIdleTimeout.get()
        );
    }

    public static class DbPoolFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public DbPoolFinding(String ruleId, String severity, String filePath,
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

    public static class DbPoolAnalysisResult {
        private final List<DbPoolFinding> findings;
        private final int datasourceConfigFileCount;
        private final int hikariConfigClassCount;
        private final boolean hasHikariConfig;
        private final boolean hasDatasourceConfig;
        private final boolean hasMaxPoolSize;
        private final boolean hasConnectionTimeout;
        private final boolean hasLeakDetection;
        private final boolean hasValidationQuery;
        private final boolean hasIdleTimeout;
        private final String schemaVersion;

                public DbPoolAnalysisResult(List<DbPoolFinding> findings,
                                    int datasourceConfigFileCount,
                                    int hikariConfigClassCount,
                                    boolean hasHikariConfig,
                                    boolean hasDatasourceConfig,
                                    boolean hasMaxPoolSize,
                                    boolean hasConnectionTimeout,
                                    boolean hasLeakDetection,
                                    boolean hasValidationQuery,
                                    boolean hasIdleTimeout) {
            this(findings, datasourceConfigFileCount, hikariConfigClassCount, hasHikariConfig, hasDatasourceConfig, hasMaxPoolSize, hasConnectionTimeout, hasLeakDetection, hasValidationQuery, hasIdleTimeout, "2.0");
        }

        public DbPoolAnalysisResult(List<DbPoolFinding> findings,
                                    int datasourceConfigFileCount,
                                    int hikariConfigClassCount,
                                    boolean hasHikariConfig,
                                    boolean hasDatasourceConfig,
                                    boolean hasMaxPoolSize,
                                    boolean hasConnectionTimeout,
                                    boolean hasLeakDetection,
                                    boolean hasValidationQuery,
                                    boolean hasIdleTimeout, String schemaVersion) {
            this.findings = findings;
            this.datasourceConfigFileCount = datasourceConfigFileCount;
            this.hikariConfigClassCount = hikariConfigClassCount;
            this.hasHikariConfig = hasHikariConfig;
            this.hasDatasourceConfig = hasDatasourceConfig;
            this.hasMaxPoolSize = hasMaxPoolSize;
            this.hasConnectionTimeout = hasConnectionTimeout;
            this.hasLeakDetection = hasLeakDetection;
            this.hasValidationQuery = hasValidationQuery;
            this.hasIdleTimeout = hasIdleTimeout;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<DbPoolFinding> findings() { return findings; }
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
        public int datasourceConfigFileCount() { return datasourceConfigFileCount; }
        public int hikariConfigClassCount() { return hikariConfigClassCount; }
        public boolean hasHikariConfig() { return hasHikariConfig; }
        public boolean hasDatasourceConfig() { return hasDatasourceConfig; }
        public boolean hasMaxPoolSize() { return hasMaxPoolSize; }
        public boolean hasConnectionTimeout() { return hasConnectionTimeout; }
        public boolean hasLeakDetection() { return hasLeakDetection; }
        public boolean hasValidationQuery() { return hasValidationQuery; }
        public boolean hasIdleTimeout() { return hasIdleTimeout; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Database Connection Pool Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Has HikariCP dependency: ").append(hasHikariConfig).append("\n");
            sb.append("Has datasource config: ").append(hasDatasourceConfig).append("\n");
            sb.append("Datasource config files: ").append(datasourceConfigFileCount).append("\n");
            sb.append("Hikari config classes: ").append(hikariConfigClassCount).append("\n");
            sb.append("Has max-pool-size: ").append(hasMaxPoolSize).append("\n");
            sb.append("Has connection-timeout: ").append(hasConnectionTimeout).append("\n");
            sb.append("Has leak-detection-threshold: ").append(hasLeakDetection).append("\n");
            sb.append("Has validation-query: ").append(hasValidationQuery).append("\n");
            sb.append("Has idle-timeout: ").append(hasIdleTimeout).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (DbPoolFinding f : findings) {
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
