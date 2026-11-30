package com.backendmcp.analysis.versioning;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes API versioning configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing API version strategy</li>
 *   <li>Inconsistent versioning across controllers</li>
 *   <li>Missing version in URL path</li>
 *   <li>Missing version in Accept header</li>
 *   <li>Missing deprecation headers</li>
 *   <li>Multiple versioning strategies mixed</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class ApiVersioningAnalyzer {

    private static final Pattern VERSION_IN_PATH_PATTERN =
        Pattern.compile("/v\\d+/|/api/v\\d+/");
    private static final Pattern VERSION_PARAM_PATTERN =
        Pattern.compile("@RequestParam.*version|version.*@RequestParam");
    private static final Pattern VERSION_HEADER_PATTERN =
        Pattern.compile("Accept.*version|version.*Accept|api-version");
    private static final Pattern DEPRECATED_PATTERN =
        Pattern.compile("@Deprecated");
    private static final Pattern REST_CONTROLLER_PATTERN =
        Pattern.compile("@RestController");
    private static final Pattern REQUEST_MAPPING_PATTERN =
        Pattern.compile("@RequestMapping|@GetMapping|@PostMapping|@PutMapping|@DeleteMapping");

        public ApiVersioningAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public ApiVersioningAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<ApiVersioningFinding> findings = new ArrayList<>();
        List<String> controllerClasses = new ArrayList<>();
        List<String> controllersWithVersion = new ArrayList<>();
        List<String> controllersWithoutVersion = new ArrayList<>();
        List<String> deprecatedEndpoints = new ArrayList<>();
        AtomicBoolean hasVersionInPath = new AtomicBoolean(false);
        AtomicBoolean hasVersionParam = new AtomicBoolean(false);
        AtomicBoolean hasVersionHeader = new AtomicBoolean(false);
        boolean mixedStrategies = false;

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
                        if (REST_CONTROLLER_PATTERN.matcher(content).find()) {
                            controllerClasses.add(filePath);

                            // Check for version in path
                            if (VERSION_IN_PATH_PATTERN.matcher(content).find()) {
                                controllersWithVersion.add(filePath);
                                hasVersionInPath.set(true);
                            } else {
                                controllersWithoutVersion.add(filePath);
                            }

                            // Check for version param
                            if (VERSION_PARAM_PATTERN.matcher(content).find()) {
                                hasVersionParam.set(true);
                            }

                            // Check for version header
                            if (VERSION_HEADER_PATTERN.matcher(content).find()) {
                                hasVersionHeader.set(true);
                            }

                            // Check for deprecated endpoints
                            if (DEPRECATED_PATTERN.matcher(content).find()) {
                                deprecatedEndpoints.add(filePath);
                                findings.add(new ApiVersioningFinding(
                                    "DEPRECATED_ENDPOINT",
                                    "Medium",
                                    filePath,
                                    "Deprecated endpoint found without migration path",
                                    "Add deprecation notice and migration guide for clients"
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

        int totalControllers = controllerClasses.size();

        // Check for mixed versioning strategies
        int strategyCount = 0;
        if (hasVersionInPath.get()) strategyCount++;
        if (hasVersionParam.get()) strategyCount++;
        if (hasVersionHeader.get()) strategyCount++;
        if (strategyCount > 1) {
            mixedStrategies = true;
            findings.add(new ApiVersioningFinding(
                "MIXED_VERSIONING_STRATEGIES",
                "Medium",
                backendRoot.toString(),
                "Multiple API versioning strategies detected (path, param, header)",
                "Standardize on a single versioning strategy for consistency"
            ));
        }

        // Check for no versioning at all
        if (totalControllers > 0 && !hasVersionInPath.get() && !hasVersionParam.get() && !hasVersionHeader.get()) {
            findings.add(new ApiVersioningFinding(
                "NO_API_VERSIONING",
                "Medium",
                backendRoot.toString(),
                totalControllers + " controller(s) without API versioning",
                "Add API versioning to support backward-compatible changes"
            ));
        }

        // Check for controllers without version
        if (!controllersWithoutVersion.isEmpty() && hasVersionInPath.get()) {
            findings.add(new ApiVersioningFinding(
                "CONTROLLER_WITHOUT_VERSION",
                "Low",
                backendRoot.toString(),
                controllersWithoutVersion.size() + " controller(s) without version in path",
                "Add version prefix (e.g., /v1/) to all controller paths"
            ));
        }

                List<ApiVersioningFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new ApiVersioningAnalysisResult(
            filteredFindings,
            controllerClasses.size(),
            controllersWithVersion.size(),
            controllersWithoutVersion.size(),
            deprecatedEndpoints.size(),
            hasVersionInPath.get(),
            hasVersionParam.get(),
            hasVersionHeader.get(),
            mixedStrategies
        );
    }

    public static class ApiVersioningFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public ApiVersioningFinding(String ruleId, String severity, String filePath,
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

    public static class ApiVersioningAnalysisResult {
        private final List<ApiVersioningFinding> findings;
        private final int controllerCount;
        private final int controllersWithVersionCount;
        private final int controllersWithoutVersionCount;
        private final int deprecatedEndpointCount;
        private final boolean hasVersionInPath;
        private final boolean hasVersionParam;
        private final boolean hasVersionHeader;
        private final boolean mixedStrategies;
        private final String schemaVersion;

                public ApiVersioningAnalysisResult(List<ApiVersioningFinding> findings,
                                           int controllerCount,
                                           int controllersWithVersionCount,
                                           int controllersWithoutVersionCount,
                                           int deprecatedEndpointCount,
                                           boolean hasVersionInPath,
                                           boolean hasVersionParam,
                                           boolean hasVersionHeader,
                                           boolean mixedStrategies) {
            this(findings, controllerCount, controllersWithVersionCount, controllersWithoutVersionCount, deprecatedEndpointCount, hasVersionInPath, hasVersionParam, hasVersionHeader, mixedStrategies, "2.0");
        }

        public ApiVersioningAnalysisResult(List<ApiVersioningFinding> findings,
                                           int controllerCount,
                                           int controllersWithVersionCount,
                                           int controllersWithoutVersionCount,
                                           int deprecatedEndpointCount,
                                           boolean hasVersionInPath,
                                           boolean hasVersionParam,
                                           boolean hasVersionHeader,
                                           boolean mixedStrategies, String schemaVersion) {
            this.findings = findings;
            this.controllerCount = controllerCount;
            this.controllersWithVersionCount = controllersWithVersionCount;
            this.controllersWithoutVersionCount = controllersWithoutVersionCount;
            this.deprecatedEndpointCount = deprecatedEndpointCount;
            this.hasVersionInPath = hasVersionInPath;
            this.hasVersionParam = hasVersionParam;
            this.hasVersionHeader = hasVersionHeader;
            this.mixedStrategies = mixedStrategies;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<ApiVersioningFinding> findings() { return findings; }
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
        public int controllersWithVersionCount() { return controllersWithVersionCount; }
        public int controllersWithoutVersionCount() { return controllersWithoutVersionCount; }
        public int deprecatedEndpointCount() { return deprecatedEndpointCount; }
        public boolean hasVersionInPath() { return hasVersionInPath; }
        public boolean hasVersionParam() { return hasVersionParam; }
        public boolean hasVersionHeader() { return hasVersionHeader; }
        public boolean mixedStrategies() { return mixedStrategies; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== API Versioning Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Controllers: ").append(controllerCount).append("\n");
            sb.append("Controllers with version: ").append(controllersWithVersionCount).append("\n");
            sb.append("Controllers without version: ").append(controllersWithoutVersionCount).append("\n");
            sb.append("Deprecated endpoints: ").append(deprecatedEndpointCount).append("\n");
            sb.append("Version in path: ").append(hasVersionInPath).append("\n");
            sb.append("Version in param: ").append(hasVersionParam).append("\n");
            sb.append("Version in header: ").append(hasVersionHeader).append("\n");
            sb.append("Mixed strategies: ").append(mixedStrategies).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (ApiVersioningFinding f : findings) {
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
