package com.backendmcp.analysis.logging;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes logging configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing SLF4J Logger in classes</li>
 *   <li>System.out.println/System.err.println usage</li>
 *   <li>Sensitive data in log messages (passwords, tokens, keys)</li>
 *   <li>Missing log level configuration</li>
 *   <li>PrintStackTrace usage</li>
 *   <li>Missing logging pattern/format</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class LoggingAnalyzer {

    private static final Pattern SLF4J_LOGGER_PATTERN =
        Pattern.compile("Logger|LoggerFactory");
    private static final Pattern SYSTEM_OUT_PATTERN =
        Pattern.compile("System\\.(out|err)\\.(print|println)");
    private static final Pattern PRINT_STACK_TRACE_PATTERN =
        Pattern.compile("printStackTrace");
    private static final Pattern SENSITIVE_LOG_PATTERN =
        Pattern.compile("(?i)(password|secret|token|api.?key|access.?key|private.?key|credential)");
    private static final Pattern LOG_LEVEL_PATTERN =
        Pattern.compile("logging\\.level");
    private static final Pattern LOG_PATTERN_CONFIG =
        Pattern.compile("logging\\.pattern");
    private static final Pattern LOGGER_DECLARATION_PATTERN =
        Pattern.compile("private\\s+static\\s+final\\s+Logger");

        public LoggingAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public LoggingAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<LoggingFinding> findings = new ArrayList<>();
        List<String> classesWithSlf4j = new ArrayList<>();
        List<String> classesWithoutSlf4j = new ArrayList<>();
        List<String> systemOutFiles = new ArrayList<>();
        List<String> printStackTraceFiles = new ArrayList<>();
        List<String> sensitiveLogFiles = new ArrayList<>();
        AtomicBoolean hasLogLevelConfig = new AtomicBoolean(false);
        AtomicBoolean hasLogPatternConfig = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Collect log config from application properties
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (LOG_LEVEL_PATTERN.matcher(content).find()) {
                                hasLogLevelConfig.set(true);
                            }
                            if (LOG_PATTERN_CONFIG.matcher(content).find()) {
                                hasLogPatternConfig.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect SLF4J Logger
                        if (SLF4J_LOGGER_PATTERN.matcher(content).find()) {
                            classesWithSlf4j.add(filePath);
                        }

                        // Detect classes that look like they should have logging (contain @Service, @Controller, @Component)
                        boolean isComponent = content.contains("@Service") ||
                            content.contains("@Controller") ||
                            content.contains("@Component") ||
                            content.contains("@Repository");

                        if (isComponent && !LOGGER_DECLARATION_PATTERN.matcher(content).find()) {
                            classesWithoutSlf4j.add(filePath);
                            findings.add(new LoggingFinding(
                                "CLASS_WITHOUT_LOGGER",
                                "Low",
                                filePath,
                                "Component class without SLF4J Logger",
                                "Add private static final Logger logger = LoggerFactory.getLogger(...)"
                            ));
                        }

                        // Detect System.out/System.err
                        for (String line : lines) {
                            if (SYSTEM_OUT_PATTERN.matcher(line).find()) {
                                systemOutFiles.add(filePath);
                                findings.add(new LoggingFinding(
                                    "SYSTEM_OUT_USAGE",
                                    "Medium",
                                    filePath,
                                    "System.out/System.err used instead of proper logging",
                                    "Replace with SLF4J logger (logger.info/warn/error)"
                                ));
                                break;
                            }
                        }

                        // Detect printStackTrace
                        for (String line : lines) {
                            if (PRINT_STACK_TRACE_PATTERN.matcher(line).find()) {
                                printStackTraceFiles.add(filePath);
                                findings.add(new LoggingFinding(
                                    "PRINT_STACK_TRACE_USAGE",
                                    "Medium",
                                    filePath,
                                    "printStackTrace() used instead of logger.error",
                                    "Use logger.error(\"Message\", exception) for proper stack trace logging"
                                ));
                                break;
                            }
                        }

                        // Detect sensitive data in log messages
                        for (String line : lines) {
                            if (SENSITIVE_LOG_PATTERN.matcher(line).find() &&
                                (line.contains("logger.") || line.contains("log.") ||
                                 line.contains("LOG.") || line.contains("LOGGER."))) {
                                sensitiveLogFiles.add(filePath);
                                findings.add(new LoggingFinding(
                                    "SENSITIVE_DATA_IN_LOGS",
                                    "High",
                                    filePath,
                                    "Potentially sensitive data logged (password, token, key, secret)",
                                    "Avoid logging sensitive values; use placeholders or redact"
                                ));
                                break;
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing log level config
        if (!hasLogLevelConfig.get()) {
            findings.add(new LoggingFinding(
                "MISSING_LOG_LEVEL_CONFIG",
                "Low",
                backendRoot.toString(),
                "No logging.level configuration found in application.properties",
                "Add logging.level.root=INFO and package-specific levels"
            ));
        }

        // Check for missing log pattern config
        if (!hasLogPatternConfig.get()) {
            findings.add(new LoggingFinding(
                "MISSING_LOG_PATTERN_CONFIG",
                "Low",
                backendRoot.toString(),
                "No logging.pattern configuration found",
                "Add logging.pattern.console and logging.pattern.file for consistent formatting"
            ));
        }

                List<LoggingFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new LoggingAnalysisResult(
            filteredFindings,
            classesWithSlf4j.size(),
            classesWithoutSlf4j.size(),
            systemOutFiles.size(),
            printStackTraceFiles.size(),
            sensitiveLogFiles.size(),
            hasLogLevelConfig.get(),
            hasLogPatternConfig.get()
        );
    }

    public static class LoggingFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public LoggingFinding(String ruleId, String severity, String filePath,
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

    public static class LoggingAnalysisResult {
        private final List<LoggingFinding> findings;
        private final int classesWithSlf4jCount;
        private final int classesWithoutSlf4jCount;
        private final int systemOutFileCount;
        private final int printStackTraceFileCount;
        private final int sensitiveLogFileCount;
        private final boolean hasLogLevelConfig;
        private final boolean hasLogPatternConfig;
        private final String schemaVersion;

                public LoggingAnalysisResult(List<LoggingFinding> findings,
                                     int classesWithSlf4jCount,
                                     int classesWithoutSlf4jCount,
                                     int systemOutFileCount,
                                     int printStackTraceFileCount,
                                     int sensitiveLogFileCount,
                                     boolean hasLogLevelConfig,
                                     boolean hasLogPatternConfig) {
            this(findings, classesWithSlf4jCount, classesWithoutSlf4jCount, systemOutFileCount, printStackTraceFileCount, sensitiveLogFileCount, hasLogLevelConfig, hasLogPatternConfig, "2.0");
        }

        public LoggingAnalysisResult(List<LoggingFinding> findings,
                                     int classesWithSlf4jCount,
                                     int classesWithoutSlf4jCount,
                                     int systemOutFileCount,
                                     int printStackTraceFileCount,
                                     int sensitiveLogFileCount,
                                     boolean hasLogLevelConfig,
                                     boolean hasLogPatternConfig, String schemaVersion) {
            this.findings = findings;
            this.classesWithSlf4jCount = classesWithSlf4jCount;
            this.classesWithoutSlf4jCount = classesWithoutSlf4jCount;
            this.systemOutFileCount = systemOutFileCount;
            this.printStackTraceFileCount = printStackTraceFileCount;
            this.sensitiveLogFileCount = sensitiveLogFileCount;
            this.hasLogLevelConfig = hasLogLevelConfig;
            this.hasLogPatternConfig = hasLogPatternConfig;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<LoggingFinding> findings() { return findings; }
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
        public int classesWithSlf4jCount() { return classesWithSlf4jCount; }
        public int classesWithoutSlf4jCount() { return classesWithoutSlf4jCount; }
        public int systemOutFileCount() { return systemOutFileCount; }
        public int printStackTraceFileCount() { return printStackTraceFileCount; }
        public int sensitiveLogFileCount() { return sensitiveLogFileCount; }
        public boolean hasLogLevelConfig() { return hasLogLevelConfig; }
        public boolean hasLogPatternConfig() { return hasLogPatternConfig; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Logging Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Classes with SLF4J Logger: ").append(classesWithSlf4jCount).append("\n");
            sb.append("Classes without Logger: ").append(classesWithoutSlf4jCount).append("\n");
            sb.append("Files with System.out/err: ").append(systemOutFileCount).append("\n");
            sb.append("Files with printStackTrace: ").append(printStackTraceFileCount).append("\n");
            sb.append("Files with sensitive data in logs: ").append(sensitiveLogFileCount).append("\n");
            sb.append("Has log level config: ").append(hasLogLevelConfig).append("\n");
            sb.append("Has log pattern config: ").append(hasLogPatternConfig).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (LoggingFinding f : findings) {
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
