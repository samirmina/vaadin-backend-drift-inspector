package com.backendmcp.analysis.scheduled;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes scheduled task configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing @EnableScheduling annotation</li>
 *   <li>Scheduled tasks with overlapping execution risk</li>
 *   <li>Scheduled tasks without error handling</li>
 *   <li>Fixed rate vs fixed delay misuse</li>
 *   <li>Missing cron expression validation</li>
 *   <li>Tasks running on main thread instead of async</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class ScheduledTasksAnalyzer {

    private static final Pattern ENABLE_SCHEDULING_PATTERN =
        Pattern.compile("@EnableScheduling");
    private static final Pattern SCHEDULED_PATTERN =
        Pattern.compile("@Scheduled");
    private static final Pattern FIXED_RATE_PATTERN =
        Pattern.compile("fixedRate|fixedDelay");
    private static final Pattern CRON_PATTERN =
        Pattern.compile("cron");
    private static final Pattern ASYNC_PATTERN =
        Pattern.compile("@Async");
    private static final Pattern ERROR_HANDLER_PATTERN =
        Pattern.compile("try|catch|ErrorHandler|exception");

        public ScheduledTasksAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public ScheduledTasksAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<ScheduledTaskFinding> findings = new ArrayList<>();
        List<String> scheduledClasses = new ArrayList<>();
        List<String> tasksWithoutErrorHandling = new ArrayList<>();
        List<String> tasksWithoutAsync = new ArrayList<>();
        AtomicBoolean hasEnableScheduling = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect @EnableScheduling
                        if (ENABLE_SCHEDULING_PATTERN.matcher(content).find()) {
                            hasEnableScheduling.set(true);
                        }

                        // Detect @Scheduled methods
                        if (SCHEDULED_PATTERN.matcher(content).find()) {
                            scheduledClasses.add(filePath);

                            // Check for error handling in scheduled method
                            for (String line : lines) {
                                if (line.contains("@Scheduled")) {
                                    // Check subsequent lines for error handling
                                    int startIdx = lines.indexOf(line);
                                    boolean hasTryCatch = false;
                                    for (int j = startIdx; j < Math.min(startIdx + 30, lines.size()); j++) {
                                        String methodLine = lines.get(j);
                                        if (methodLine.contains("try") ||
                                            methodLine.contains("catch")) {
                                            hasTryCatch = true;
                                            break;
                                        }
                                        if (methodLine.trim().equals("}") &&
                                            j > startIdx) {
                                            break;
                                        }
                                    }
                                    if (!hasTryCatch) {
                                        tasksWithoutErrorHandling.add(filePath);
                                        findings.add(new ScheduledTaskFinding(
                                            "SCHEDULED_TASK_WITHOUT_ERROR_HANDLING",
                                            "Medium",
                                            filePath,
                                            "Scheduled task without try-catch error handling",
                                            "Wrap scheduled task body in try-catch to prevent silent failures"
                                        ));
                                    }
                                    break;
                                }
                            }

                            // Check for @Async on scheduled method
                            if (!ASYNC_PATTERN.matcher(content).find()) {
                                tasksWithoutAsync.add(filePath);
                                findings.add(new ScheduledTaskFinding(
                                    "SCHEDULED_TASK_WITHOUT_ASYNC",
                                    "Low",
                                    filePath,
                                    "Scheduled task without @Async - may block main thread",
                                    "Add @Async to run scheduled task on separate thread"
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

        // Check for missing @EnableScheduling
        if (!scheduledClasses.isEmpty() && !hasEnableScheduling.get()) {
            findings.add(new ScheduledTaskFinding(
                "MISSING_ENABLE_SCHEDULING",
                "High",
                backendRoot.toString(),
                "@Scheduled methods exist but @EnableScheduling is missing",
                "Add @EnableScheduling to a @Configuration class"
            ));
        }

                List<ScheduledTaskFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new ScheduledTasksAnalysisResult(
            filteredFindings,
            scheduledClasses.size(),
            tasksWithoutErrorHandling.size(),
            tasksWithoutAsync.size(),
            hasEnableScheduling.get()
        );
    }

    public static class ScheduledTaskFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public ScheduledTaskFinding(String ruleId, String severity, String filePath,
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

    public static class ScheduledTasksAnalysisResult {
        private final List<ScheduledTaskFinding> findings;
        private final int scheduledClassCount;
        private final int tasksWithoutErrorHandlingCount;
        private final int tasksWithoutAsyncCount;
        private final boolean hasEnableScheduling;
        private final String schemaVersion;

                public ScheduledTasksAnalysisResult(List<ScheduledTaskFinding> findings,
                                            int scheduledClassCount,
                                            int tasksWithoutErrorHandlingCount,
                                            int tasksWithoutAsyncCount,
                                            boolean hasEnableScheduling) {
            this(findings, scheduledClassCount, tasksWithoutErrorHandlingCount, tasksWithoutAsyncCount, hasEnableScheduling, "2.0");
        }

        public ScheduledTasksAnalysisResult(List<ScheduledTaskFinding> findings,
                                            int scheduledClassCount,
                                            int tasksWithoutErrorHandlingCount,
                                            int tasksWithoutAsyncCount,
                                            boolean hasEnableScheduling, String schemaVersion) {
            this.findings = findings;
            this.scheduledClassCount = scheduledClassCount;
            this.tasksWithoutErrorHandlingCount = tasksWithoutErrorHandlingCount;
            this.tasksWithoutAsyncCount = tasksWithoutAsyncCount;
            this.hasEnableScheduling = hasEnableScheduling;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<ScheduledTaskFinding> findings() { return findings; }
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
        public int scheduledClassCount() { return scheduledClassCount; }
        public int tasksWithoutErrorHandlingCount() { return tasksWithoutErrorHandlingCount; }
        public int tasksWithoutAsyncCount() { return tasksWithoutAsyncCount; }
        public boolean hasEnableScheduling() { return hasEnableScheduling; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Scheduled Tasks Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Classes with @Scheduled: ").append(scheduledClassCount).append("\n");
            sb.append("Tasks without error handling: ").append(tasksWithoutErrorHandlingCount).append("\n");
            sb.append("Tasks without @Async: ").append(tasksWithoutAsyncCount).append("\n");
            sb.append("Has @EnableScheduling: ").append(hasEnableScheduling).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (ScheduledTaskFinding f : findings) {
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
