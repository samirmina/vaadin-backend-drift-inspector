package com.backendmcp.analysis.pagination;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes pagination and sorting configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing default page size configuration</li>
 *   <li>Missing max page size limit</li>
 *   <li>Controllers without Pageable parameter</li>
 *   <li>Missing sort parameter validation</li>
 *   <li>Pagination without sort support</li>
 *   <li>Default sort not configured</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class PaginationSortingAnalyzer {

    private static final Pattern PAGEABLE_PATTERN =
        Pattern.compile("Pageable|PageRequest");
    private static final Pattern PAGE_CONFIG_PATTERN =
        Pattern.compile("spring\\.data\\.pageable");
    private static final Pattern MAX_PAGE_SIZE_PATTERN =
        Pattern.compile("max-page-size|maxPageSize");
    private static final Pattern DEFAULT_PAGE_SIZE_PATTERN =
        Pattern.compile("default-page-size|defaultPageSize");
    private static final Pattern SORT_PATTERN =
        Pattern.compile("Sort|sort");
    private static final Pattern REQUEST_PARAM_PATTERN =
        Pattern.compile("@RequestParam|@PathVariable");
    private static final Pattern CONTROLLER_PATTERN =
        Pattern.compile("@RestController|@Controller");

        public PaginationSortingAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public PaginationSortingAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<PaginationSortingFinding> findings = new ArrayList<>();
        List<String> controllerClasses = new ArrayList<>();
        List<String> controllersWithPageable = new ArrayList<>();
        List<String> controllersWithoutPageable = new ArrayList<>();
        List<String> controllersWithoutSort = new ArrayList<>();
        AtomicBoolean hasPageConfig = new AtomicBoolean(false);
        AtomicBoolean hasMaxPageSize = new AtomicBoolean(false);
        AtomicBoolean hasDefaultPageSize = new AtomicBoolean(false);
        AtomicBoolean hasDefaultSort = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Check application config for pagination settings
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (PAGE_CONFIG_PATTERN.matcher(content).find()) {
                                hasPageConfig.set(true);
                            }
                            if (MAX_PAGE_SIZE_PATTERN.matcher(content).find()) {
                                hasMaxPageSize.set(true);
                            }
                            if (DEFAULT_PAGE_SIZE_PATTERN.matcher(content).find()) {
                                hasDefaultPageSize.set(true);
                            }
                            if (content.contains("default-sort") ||
                                content.contains("defaultSort")) {
                                hasDefaultSort.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect controller classes
                        if (CONTROLLER_PATTERN.matcher(content).find()) {
                            controllerClasses.add(filePath);

                            // Check for Pageable usage
                            if (PAGEABLE_PATTERN.matcher(content).find()) {
                                controllersWithPageable.add(filePath);
                            } else {
                                controllersWithoutPageable.add(filePath);
                            }

                            // Check for sort support
                            if (!SORT_PATTERN.matcher(content).find()) {
                                controllersWithoutSort.add(filePath);
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing page config
        if (!controllerClasses.isEmpty() && !hasPageConfig.get()) {
            findings.add(new PaginationSortingFinding(
                "MISSING_PAGE_CONFIG",
                "Medium",
                backendRoot.toString(),
                "Controllers exist but no spring.data.pageable configuration found",
                "Add spring.data.pageable.default-page-size and max-page-size"
            ));
        }

        // Check for missing max page size
        if (hasPageConfig.get() && !hasMaxPageSize.get()) {
            findings.add(new PaginationSortingFinding(
                "MISSING_MAX_PAGE_SIZE",
                "Medium",
                backendRoot.toString(),
                "No max-page-size configured; clients can request unlimited pages",
                "Set spring.data.pageable.max-page-size to prevent excessive data retrieval"
            ));
        }

        // Check for missing default page size
        if (hasPageConfig.get() && !hasDefaultPageSize.get()) {
            findings.add(new PaginationSortingFinding(
                "MISSING_DEFAULT_PAGE_SIZE",
                "Low",
                backendRoot.toString(),
                "No default-page-size configured",
                "Set spring.data.pageable.default-page-size for consistent defaults"
            ));
        }

        // Check for missing default sort
        if (hasPageConfig.get() && !hasDefaultSort.get()) {
            findings.add(new PaginationSortingFinding(
                "MISSING_DEFAULT_SORT",
                "Low",
                backendRoot.toString(),
                "No default sort configured for paginated queries",
                "Set spring.data.pageable.default-sort for consistent ordering"
            ));
        }

        // Check for controllers without Pageable
        if (!controllersWithoutPageable.isEmpty()) {
            findings.add(new PaginationSortingFinding(
                "CONTROLLER_WITHOUT_PAGEABLE",
                "Low",
                backendRoot.toString(),
                controllersWithoutPageable.size() + " controller(s) without Pageable parameter",
                "Add Pageable parameter to list endpoints for pagination support"
            ));
        }

        // Check for controllers without sort
        if (!controllersWithoutSort.isEmpty()) {
            findings.add(new PaginationSortingFinding(
                "CONTROLLER_WITHOUT_SORT",
                "Low",
                backendRoot.toString(),
                controllersWithoutSort.size() + " controller(s) without sort support",
                "Add Sort parameter to allow client-controlled ordering"
            ));
        }

                List<PaginationSortingFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new PaginationSortingAnalysisResult(
            filteredFindings,
            controllerClasses.size(),
            controllersWithPageable.size(),
            controllersWithoutPageable.size(),
            controllersWithoutSort.size(),
            hasPageConfig.get(),
            hasMaxPageSize.get(),
            hasDefaultPageSize.get(),
            hasDefaultSort.get()
        );
    }

    public static class PaginationSortingFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public PaginationSortingFinding(String ruleId, String severity, String filePath,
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

    public static class PaginationSortingAnalysisResult {
        private final List<PaginationSortingFinding> findings;
        private final int controllerCount;
        private final int controllersWithPageableCount;
        private final int controllersWithoutPageableCount;
        private final int controllersWithoutSortCount;
        private final boolean hasPageConfig;
        private final boolean hasMaxPageSize;
        private final boolean hasDefaultPageSize;
        private final boolean hasDefaultSort;
        private final String schemaVersion;

                public PaginationSortingAnalysisResult(List<PaginationSortingFinding> findings,
                                               int controllerCount,
                                               int controllersWithPageableCount,
                                               int controllersWithoutPageableCount,
                                               int controllersWithoutSortCount,
                                               boolean hasPageConfig,
                                               boolean hasMaxPageSize,
                                               boolean hasDefaultPageSize,
                                               boolean hasDefaultSort) {
            this(findings, controllerCount, controllersWithPageableCount, controllersWithoutPageableCount, controllersWithoutSortCount, hasPageConfig, hasMaxPageSize, hasDefaultPageSize, hasDefaultSort, "2.0");
        }

        public PaginationSortingAnalysisResult(List<PaginationSortingFinding> findings,
                                               int controllerCount,
                                               int controllersWithPageableCount,
                                               int controllersWithoutPageableCount,
                                               int controllersWithoutSortCount,
                                               boolean hasPageConfig,
                                               boolean hasMaxPageSize,
                                               boolean hasDefaultPageSize,
                                               boolean hasDefaultSort, String schemaVersion) {
            this.findings = findings;
            this.controllerCount = controllerCount;
            this.controllersWithPageableCount = controllersWithPageableCount;
            this.controllersWithoutPageableCount = controllersWithoutPageableCount;
            this.controllersWithoutSortCount = controllersWithoutSortCount;
            this.hasPageConfig = hasPageConfig;
            this.hasMaxPageSize = hasMaxPageSize;
            this.hasDefaultPageSize = hasDefaultPageSize;
            this.hasDefaultSort = hasDefaultSort;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<PaginationSortingFinding> findings() { return findings; }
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
        public int controllersWithPageableCount() { return controllersWithPageableCount; }
        public int controllersWithoutPageableCount() { return controllersWithoutPageableCount; }
        public int controllersWithoutSortCount() { return controllersWithoutSortCount; }
        public boolean hasPageConfig() { return hasPageConfig; }
        public boolean hasMaxPageSize() { return hasMaxPageSize; }
        public boolean hasDefaultPageSize() { return hasDefaultPageSize; }
        public boolean hasDefaultSort() { return hasDefaultSort; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Pagination & Sorting Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Controllers: ").append(controllerCount).append("\n");
            sb.append("Controllers with Pageable: ").append(controllersWithPageableCount).append("\n");
            sb.append("Controllers without Pageable: ").append(controllersWithoutPageableCount).append("\n");
            sb.append("Controllers without Sort: ").append(controllersWithoutSortCount).append("\n");
            sb.append("Has page config: ").append(hasPageConfig).append("\n");
            sb.append("Has max page size: ").append(hasMaxPageSize).append("\n");
            sb.append("Has default page size: ").append(hasDefaultPageSize).append("\n");
            sb.append("Has default sort: ").append(hasDefaultSort).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (PaginationSortingFinding f : findings) {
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
