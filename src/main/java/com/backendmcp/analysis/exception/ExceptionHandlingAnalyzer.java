package com.backendmcp.analysis.exception;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes exception handling configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing {@code @ControllerAdvice} global exception handler</li>
 *   <li>Controllers without local exception handling</li>
 *   <li>Unhandled exception types in controller methods</li>
 *   <li>Missing {@code @ResponseStatus} on custom exceptions</li>
 *   <li>Raw exception exposure in responses</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class ExceptionHandlingAnalyzer {

    private static final Pattern CONTROLLER_ADVICE_PATTERN =
        Pattern.compile("@ControllerAdvice");
    private static final Pattern REST_CONTROLLER_PATTERN =
        Pattern.compile("@RestController");
    private static final Pattern CONTROLLER_PATTERN =
        Pattern.compile("@Controller\\b");
    private static final Pattern EXCEPTION_HANDLER_PATTERN =
        Pattern.compile("@ExceptionHandler");
    private static final Pattern RESPONSE_STATUS_PATTERN =
        Pattern.compile("@ResponseStatus");
    private static final Pattern THROWS_PATTERN =
        Pattern.compile("throws\\s+([\\w\\s,<>\\?]+)");
    private static final Pattern RESPONSE_ENTITY_PATTERN =
        Pattern.compile("ResponseEntity");
    private static final Pattern CUSTOM_EXCEPTION_PATTERN =
        Pattern.compile("class\\s+(\\w+Exception)\\s+extends");

        public ExceptionHandlingAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public ExceptionHandlingAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<ExceptionFinding> findings = new ArrayList<>();
        List<String> controllerClasses = new ArrayList<>();
        List<String> adviceClasses = new ArrayList<>();
        List<String> customExceptions = new ArrayList<>();
        AtomicBoolean hasGlobalAdvice = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String fileName = file.getFileName().toString();

                        // Detect @ControllerAdvice classes
                        if (CONTROLLER_ADVICE_PATTERN.matcher(content).find()) {
                            adviceClasses.add(file.toString());
                            hasGlobalAdvice.set(true);
                        }

                        // Detect @RestController and @Controller classes
                        if (REST_CONTROLLER_PATTERN.matcher(content).find() ||
                            CONTROLLER_PATTERN.matcher(content).find()) {
                            controllerClasses.add(file.toString());

                            // Check if controller has local @ExceptionHandler
                            if (!EXCEPTION_HANDLER_PATTERN.matcher(content).find()) {
                                findings.add(new ExceptionFinding(
                                    "CONTROLLER_WITHOUT_LOCAL_EXCEPTION_HANDLER",
                                    "Medium",
                                    file.toString(),
                                    "Controller has no local @ExceptionHandler methods",
                                    "Add @ExceptionHandler methods or rely on @ControllerAdvice"
                                ));
                            }

                            // Check for custom exceptions thrown
                            Matcher exMatcher = CUSTOM_EXCEPTION_PATTERN.matcher(content);
                            while (exMatcher.find()) {
                                customExceptions.add(exMatcher.group(1));
                            }

                            // Check methods that throw exceptions without handling
                            for (String line : lines) {
                                Matcher throwsMatcher = THROWS_PATTERN.matcher(line);
                                if (throwsMatcher.find()) {
                                    String thrownTypes = throwsMatcher.group(1);
                                    String[] types = thrownTypes.split(",");
                                    for (String type : types) {
                                        type = type.trim();
                                        if (type.endsWith("Exception") ||
                                            type.endsWith("RuntimeException") ||
                                            type.endsWith("Error")) {
                                            findings.add(new ExceptionFinding(
                                                "UNHANDLED_EXCEPTION_THROWN",
                                                "Medium",
                                                file.toString(),
                                                "Method throws unhandled exception: " + type,
                                                "Add @ExceptionHandler for " + type +
                                                    " or wrap in try-catch with error response"
                                            ));
                                        }
                                    }
                                }
                            }
                        }

                        // Detect custom exception classes without @ResponseStatus
                        Matcher customExMatcher = CUSTOM_EXCEPTION_PATTERN.matcher(content);
                        while (customExMatcher.find()) {
                            String exName = customExMatcher.group(1);
                            if (!RESPONSE_STATUS_PATTERN.matcher(content).find()) {
                                findings.add(new ExceptionFinding(
                                    "CUSTOM_EXCEPTION_WITHOUT_RESPONSE_STATUS",
                                    "Low",
                                    file.toString(),
                                    "Custom exception " + exName +
                                        " has no @ResponseStatus annotation",
                                    "Add @ResponseStatus with appropriate HTTP status code"
                                ));
                            }
                        }

                        // Check for raw exception exposure
                        for (String line : lines) {
                            if (line.contains("printStackTrace") ||
                                line.contains("e.getMessage()") &&
                                line.contains("return")) {
                                findings.add(new ExceptionFinding(
                                    "RAW_EXCEPTION_EXPOSURE",
                                    "Medium",
                                    file.toString(),
                                    "Raw exception details may be exposed in response",
                                    "Use generic error messages; log details server-side"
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

        // Check for missing global advice
        if (!controllerClasses.isEmpty() && !hasGlobalAdvice.get()) {
            findings.add(new ExceptionFinding(
                "MISSING_GLOBAL_EXCEPTION_HANDLER",
                "High",
                backendRoot.toString(),
                "No @ControllerAdvice found; exceptions may return raw 500 errors",
                "Create a @ControllerAdvice class with @ExceptionHandler methods"
            ));
        }

                List<ExceptionFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new ExceptionHandlingAnalysisResult(
            filteredFindings,
            controllerClasses.size(),
            adviceClasses.size(),
            customExceptions.size(),
            hasGlobalAdvice.get()
        );
    }

    public static class ExceptionFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public ExceptionFinding(String ruleId, String severity, String filePath,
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

    public static class ExceptionHandlingAnalysisResult {
        private final List<ExceptionFinding> findings;
        private final int controllerCount;
        private final int adviceCount;
        private final int customExceptionCount;
        private final boolean hasGlobalAdvice;
        private final String schemaVersion;

                public ExceptionHandlingAnalysisResult(List<ExceptionFinding> findings,
                                               int controllerCount,
                                               int adviceCount,
                                               int customExceptionCount,
                                               boolean hasGlobalAdvice) {
            this(findings, controllerCount, adviceCount, customExceptionCount, hasGlobalAdvice, "2.0");
        }

        public ExceptionHandlingAnalysisResult(List<ExceptionFinding> findings,
                                               int controllerCount,
                                               int adviceCount,
                                               int customExceptionCount,
                                               boolean hasGlobalAdvice, String schemaVersion) {
            this.findings = findings;
            this.controllerCount = controllerCount;
            this.adviceCount = adviceCount;
            this.customExceptionCount = customExceptionCount;
            this.hasGlobalAdvice = hasGlobalAdvice;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<ExceptionFinding> findings() { return findings; }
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
        public int controllerCount() { return controllerCount; }
        public int adviceCount() { return adviceCount; }
        public int customExceptionCount() { return customExceptionCount; }
        public boolean hasGlobalAdvice() { return hasGlobalAdvice; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Exception Handling Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Controllers: ").append(controllerCount).append("\n");
            sb.append("Global exception handlers (@ControllerAdvice): ").append(adviceCount).append("\n");
            sb.append("Custom exceptions: ").append(customExceptionCount).append("\n");
            sb.append("Has global advice: ").append(hasGlobalAdvice).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (ExceptionFinding f : findings) {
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
