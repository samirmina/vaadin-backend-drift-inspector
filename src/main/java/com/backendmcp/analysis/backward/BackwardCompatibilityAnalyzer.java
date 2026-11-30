package com.backendmcp.analysis.backward;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes backward compatibility in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Removed public methods</li>
 *   <li>Changed method signatures</li>
 *   <li>Removed endpoint paths</li>
 *   <li>Changed request/response types</li>
 *   <li>Removed enum values</li>
 *   <li>Changed field types</li>
 * </ul>
 * <p>
 * Note: This performs single-snapshot analysis. For diff-based analysis,
 * compare against a previous version's model.
 * <p>
 * All detection is static source analysis.
 */
public class BackwardCompatibilityAnalyzer {

    private static final Pattern PUBLIC_METHOD_PATTERN =
        Pattern.compile("public\\s+\\w+\\s+\\w+\\s*\\(");
    private static final Pattern ENDPOINT_PATH_PATTERN =
        Pattern.compile("@(GetMapping|PostMapping|PutMapping|DeleteMapping|PatchMapping|RequestMapping)\\s*\\(\\s*[\"']([^\"']+)[\"']");
    private static final Pattern ENUM_VALUE_PATTERN =
        Pattern.compile("^\\s+([A-Z_]+)\\s*,?$");
    private static final Pattern REQUEST_BODY_PATTERN =
        Pattern.compile("@RequestBody");
    private static final Pattern RESPONSE_ENTITY_PATTERN =
        Pattern.compile("ResponseEntity");

        public BackwardCompatibilityAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public BackwardCompatibilityAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<BackwardCompatibilityFinding> findings = new ArrayList<>();
        List<String> publicMethods = new ArrayList<>();
        List<String> endpointPaths = new ArrayList<>();
        List<String> enumValues = new ArrayList<>();
        List<String> requestBodyTypes = new ArrayList<>();

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect public methods
                        Matcher methodMatcher = PUBLIC_METHOD_PATTERN.matcher(content);
                        while (methodMatcher.find()) {
                            publicMethods.add(methodMatcher.group());
                        }

                        // Detect endpoint paths
                        Matcher endpointMatcher = ENDPOINT_PATH_PATTERN.matcher(content);
                        while (endpointMatcher.find()) {
                            endpointPaths.add(endpointMatcher.group(2));
                        }

                        // Detect enum values
                        Matcher enumMatcher = ENUM_VALUE_PATTERN.matcher(content);
                        while (enumMatcher.find()) {
                            enumValues.add(enumMatcher.group(1));
                        }

                        // Detect request body types
                        if (REQUEST_BODY_PATTERN.matcher(content).find()) {
                            requestBodyTypes.add(filePath);
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Analyze for potential breaking changes
        // Note: Without a previous version to compare, we flag potential issues
        Set<String> uniquePaths = new HashSet<>(endpointPaths);
        Set<String> uniqueEnumValues = new HashSet<>(enumValues);

        // Flag endpoints with path variables that could change
        for (String path : uniquePaths) {
            if (path.contains("{") && path.contains("}")) {
                findings.add(new BackwardCompatibilityFinding(
                    "PATH_VARIABLE_ENDPOINT",
                    "Low",
                    backendRoot.toString(),
                    "Endpoint with path variable: " + path,
                    "Ensure path variable type changes are backward compatible"
                ));
            }
        }

        // Flag enum values (changes are breaking)
        if (!enumValues.isEmpty()) {
            findings.add(new BackwardCompatibilityFinding(
                "ENUM_VALUES_PRESENT",
                "Medium",
                backendRoot.toString(),
                enumValues.size() + " enum value(s) detected - removing any is a breaking change",
                "Never remove enum values; add new ones instead"
            ));
        }

        // Flag response entity usage (type changes are breaking)
        if (!requestBodyTypes.isEmpty()) {
            findings.add(new BackwardCompatibilityFinding(
                "REQUEST_BODY_USAGE",
                "Medium",
                backendRoot.toString(),
                requestBodyTypes.size() + " file(s) use @RequestBody - changing DTO structure is breaking",
                "Add new fields instead of modifying existing ones; use DTO versioning"
            ));
        }

                List<BackwardCompatibilityFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new BackwardCompatibilityAnalysisResult(
            filteredFindings,
            publicMethods.size(),
            endpointPaths.size(),
            enumValues.size(),
            requestBodyTypes.size(),
            uniquePaths.size(),
            uniqueEnumValues.size()
        );
    }

    public static class BackwardCompatibilityFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public BackwardCompatibilityFinding(String ruleId, String severity, String filePath,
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

    public static class BackwardCompatibilityAnalysisResult {
        private final List<BackwardCompatibilityFinding> findings;
        private final int publicMethodCount;
        private final int endpointPathCount;
        private final int enumValueCount;
        private final int requestBodyTypeCount;
        private final int uniquePathCount;
        private final int uniqueEnumValueCount;
        private final String schemaVersion;

                public BackwardCompatibilityAnalysisResult(List<BackwardCompatibilityFinding> findings,
                                                   int publicMethodCount,
                                                   int endpointPathCount,
                                                   int enumValueCount,
                                                   int requestBodyTypeCount,
                                                   int uniquePathCount,
                                                   int uniqueEnumValueCount) {
            this(findings, publicMethodCount, endpointPathCount, enumValueCount, requestBodyTypeCount, uniquePathCount, uniqueEnumValueCount, "2.0");
        }

        public BackwardCompatibilityAnalysisResult(List<BackwardCompatibilityFinding> findings,
                                                   int publicMethodCount,
                                                   int endpointPathCount,
                                                   int enumValueCount,
                                                   int requestBodyTypeCount,
                                                   int uniquePathCount,
                                                   int uniqueEnumValueCount, String schemaVersion) {
            this.findings = findings;
            this.publicMethodCount = publicMethodCount;
            this.endpointPathCount = endpointPathCount;
            this.enumValueCount = enumValueCount;
            this.requestBodyTypeCount = requestBodyTypeCount;
            this.uniquePathCount = uniquePathCount;
            this.uniqueEnumValueCount = uniqueEnumValueCount;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<BackwardCompatibilityFinding> findings() { return findings; }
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
        public int publicMethodCount() { return publicMethodCount; }
        public int endpointPathCount() { return endpointPathCount; }
        public int enumValueCount() { return enumValueCount; }
        public int requestBodyTypeCount() { return requestBodyTypeCount; }
        public int uniquePathCount() { return uniquePathCount; }
        public int uniqueEnumValueCount() { return uniqueEnumValueCount; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Backward Compatibility Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Public methods: ").append(publicMethodCount).append("\n");
            sb.append("Endpoint paths: ").append(endpointPathCount).append("\n");
            sb.append("Unique paths: ").append(uniquePathCount).append("\n");
            sb.append("Enum values: ").append(enumValueCount).append("\n");
            sb.append("Unique enum values: ").append(uniqueEnumValueCount).append("\n");
            sb.append("Request body types: ").append(requestBodyTypeCount).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (BackwardCompatibilityFinding f : findings) {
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
