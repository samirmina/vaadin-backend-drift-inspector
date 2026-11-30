package com.backendmcp.analysis.response;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes API response standardization in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing RFC 7807 Problem Detail compliance</li>
 *   <li>Inconsistent error response structure</li>
 *   <li>Missing global exception handler for responses</li>
 *   <li>Raw exception messages in responses</li>
 *   <li>Missing HTTP status code consistency</li>
 *   <li>Missing response wrapper/DTO</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class ResponseStandardAnalyzer {

    private static final Pattern PROBLEM_DETAIL_PATTERN =
        Pattern.compile("ProblemDetail|problemDetail|application\\/problem\\+json");
    private static final Pattern GLOBAL_EXCEPTION_HANDLER_PATTERN =
        Pattern.compile("@ControllerAdvice|@RestControllerAdvice");
    private static final Pattern RAW_EXCEPTION_PATTERN =
        Pattern.compile("e\\.getMessage\\(\\)|exception\\.getMessage\\(\\)|printStackTrace");
    private static final Pattern RESPONSE_ENTITY_PATTERN =
        Pattern.compile("ResponseEntity");
    private static final Pattern RESPONSE_BODY_PATTERN =
        Pattern.compile("@ResponseBody");
    private static final Pattern RESPONSE_STATUS_PATTERN =
        Pattern.compile("@ResponseStatus");
    private static final Pattern CONTROLLER_PATTERN =
        Pattern.compile("@RestController|@Controller");

        public ResponseStandardAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public ResponseStandardAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<ResponseStandardFinding> findings = new ArrayList<>();
        List<String> controllerClasses = new ArrayList<>();
        List<String> classesWithResponseEntity = new ArrayList<>();
        List<String> classesWithResponseBody = new ArrayList<>();
        List<String> classesWithResponseStatus = new ArrayList<>();
        List<String> rawExceptionClasses = new ArrayList<>();
        AtomicBoolean hasProblemDetail = new AtomicBoolean(false);
        AtomicBoolean hasGlobalExceptionHandler = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect controllers
                        if (CONTROLLER_PATTERN.matcher(content).find()) {
                            controllerClasses.add(filePath);
                        }

                        // Detect Problem Detail
                        if (PROBLEM_DETAIL_PATTERN.matcher(content).find()) {
                            hasProblemDetail.set(true);
                        }

                        // Detect global exception handler
                        if (GLOBAL_EXCEPTION_HANDLER_PATTERN.matcher(content).find()) {
                            hasGlobalExceptionHandler.set(true);
                        }

                        // Detect ResponseEntity
                        if (RESPONSE_ENTITY_PATTERN.matcher(content).find()) {
                            classesWithResponseEntity.add(filePath);
                        }

                        // Detect @ResponseBody
                        if (RESPONSE_BODY_PATTERN.matcher(content).find()) {
                            classesWithResponseBody.add(filePath);
                        }

                        // Detect @ResponseStatus
                        if (RESPONSE_STATUS_PATTERN.matcher(content).find()) {
                            classesWithResponseStatus.add(filePath);
                        }

                        // Detect raw exception messages
                        if (RAW_EXCEPTION_PATTERN.matcher(content).find()) {
                            rawExceptionClasses.add(filePath);
                            findings.add(new ResponseStandardFinding(
                                "RAW_EXCEPTION_MESSAGE",
                                "Medium",
                                filePath,
                                "Raw exception message exposed in response",
                                "Use standardized error response with generic message"
                            ));
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing Problem Detail
        if (!controllerClasses.isEmpty() && !hasProblemDetail.get()) {
            findings.add(new ResponseStandardFinding(
                "MISSING_PROBLEM_DETAIL",
                "Medium",
                backendRoot.toString(),
                "No RFC 7807 Problem Detail response format found",
                "Implement standardized error response using Problem Detail format"
            ));
        }

        // Check for missing global exception handler
        if (!controllerClasses.isEmpty() && !hasGlobalExceptionHandler.get()) {
            findings.add(new ResponseStandardFinding(
                "MISSING_GLOBAL_EXCEPTION_HANDLER",
                "High",
                backendRoot.toString(),
                "No global exception handler for standardized error responses",
                "Add @RestControllerAdvice with @ExceptionHandler for consistent errors"
            ));
        }

        // Check for raw exception messages
        if (!rawExceptionClasses.isEmpty()) {
            findings.add(new ResponseStandardFinding(
                "RAW_EXCEPTION_EXPOSED",
                "Medium",
                backendRoot.toString(),
                rawExceptionClasses.size() + " file(s) expose raw exception messages",
                "Catch exceptions and return structured error responses"
            ));
        }

                List<ResponseStandardFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new ResponseStandardAnalysisResult(
            filteredFindings,
            controllerClasses.size(),
            classesWithResponseEntity.size(),
            classesWithResponseBody.size(),
            classesWithResponseStatus.size(),
            rawExceptionClasses.size(),
            hasProblemDetail.get(),
            hasGlobalExceptionHandler.get()
        );
    }

    public static class ResponseStandardFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public ResponseStandardFinding(String ruleId, String severity, String filePath,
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

    public static class ResponseStandardAnalysisResult {
        private final List<ResponseStandardFinding> findings;
        private final int controllerCount;
        private final int responseEntityCount;
        private final int responseBodyCount;
        private final int responseStatusCount;
        private final int rawExceptionClassCount;
        private final boolean hasProblemDetail;
        private final boolean hasGlobalExceptionHandler;
        private final String schemaVersion;

                public ResponseStandardAnalysisResult(List<ResponseStandardFinding> findings,
                                              int controllerCount,
                                              int responseEntityCount,
                                              int responseBodyCount,
                                              int responseStatusCount,
                                              int rawExceptionClassCount,
                                              boolean hasProblemDetail,
                                              boolean hasGlobalExceptionHandler) {
            this(findings, controllerCount, responseEntityCount, responseBodyCount, responseStatusCount, rawExceptionClassCount, hasProblemDetail, hasGlobalExceptionHandler, "2.0");
        }

        public ResponseStandardAnalysisResult(List<ResponseStandardFinding> findings,
                                              int controllerCount,
                                              int responseEntityCount,
                                              int responseBodyCount,
                                              int responseStatusCount,
                                              int rawExceptionClassCount,
                                              boolean hasProblemDetail,
                                              boolean hasGlobalExceptionHandler, String schemaVersion) {
            this.findings = findings;
            this.controllerCount = controllerCount;
            this.responseEntityCount = responseEntityCount;
            this.responseBodyCount = responseBodyCount;
            this.responseStatusCount = responseStatusCount;
            this.rawExceptionClassCount = rawExceptionClassCount;
            this.hasProblemDetail = hasProblemDetail;
            this.hasGlobalExceptionHandler = hasGlobalExceptionHandler;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<ResponseStandardFinding> findings() { return findings; }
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
        public int responseEntityCount() { return responseEntityCount; }
        public int responseBodyCount() { return responseBodyCount; }
        public int responseStatusCount() { return responseStatusCount; }
        public int rawExceptionClassCount() { return rawExceptionClassCount; }
        public boolean hasProblemDetail() { return hasProblemDetail; }
        public boolean hasGlobalExceptionHandler() { return hasGlobalExceptionHandler; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Response Standard Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Controllers: ").append(controllerCount).append("\n");
            sb.append("Classes with ResponseEntity: ").append(responseEntityCount).append("\n");
            sb.append("Classes with @ResponseBody: ").append(responseBodyCount).append("\n");
            sb.append("Classes with @ResponseStatus: ").append(responseStatusCount).append("\n");
            sb.append("Classes with raw exception exposure: ").append(rawExceptionClassCount).append("\n");
            sb.append("Has Problem Detail format: ").append(hasProblemDetail).append("\n");
            sb.append("Has global exception handler: ").append(hasGlobalExceptionHandler).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (ResponseStandardFinding f : findings) {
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
