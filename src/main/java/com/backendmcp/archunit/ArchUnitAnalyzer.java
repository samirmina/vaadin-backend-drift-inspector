package com.backendmcp.archunit;

import com.backendmcp.platform.BuildResult;
import com.backendmcp.platform.ProjectBuilder;
import com.backendmcp.platform.TargetProject;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

/**
 * Unified ArchUnit analyzer that runs all architecture rules against a target project.
 */
public final class ArchUnitAnalyzer {

    public ArchUnitAnalyzer() {}

    public record ArchUnitResult(
        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion") String schemaVersion,
        String projectRoot,
        boolean success,
        int totalViolations,
        Map<String, List<String>> violationsByRule,
        Map<String, Integer> violationCounts,
        long durationMs
    ) {
        public ArchUnitResult(String projectRoot, boolean success, int totalViolations,
                              Map<String, List<String>> violationsByRule,
                              Map<String, Integer> violationCounts, long durationMs) {
            this("2.0", projectRoot, success, totalViolations, violationsByRule, violationCounts, durationMs);
        }
        public String toSummary() {
            return "ArchUnitResult[schemaVersion=" + schemaVersion + ", success=" + success
                    + ", totalViolations=" + totalViolations + ", rules=" + (violationsByRule == null ? 0 : violationsByRule.size()) + "]";
        }
    }

    /**
     * Run all ArchUnit rules against a project.
     */
    public ArchUnitResult analyze(Path projectRoot) {
        long start = System.currentTimeMillis();
        
        try {
            // Try to build first if needed
            TargetProject project = TargetProject.discover(projectRoot).orElse(null);
            if (project != null) {
                ProjectBuilder builder = new ProjectBuilder(projectRoot);
                BuildResult buildResult = builder.compile();
                if (!buildResult.success()) {
                    return new ArchUnitResult(
                        projectRoot.toString(),
                        false,
                        -1,
                        Map.of("build", List.of("Build failed: " + buildResult.stderr())),
                        Map.of("build", -1),
                        System.currentTimeMillis() - start
                    );
                }
            }

            // Run all rule categories
            Map<String, List<String>> allViolations = new java.util.HashMap<>();
            
            // Transaction rules
            allViolations.putAll(ArchUnitTransactionRules.runChecks(projectRoot));
            
            // Security rules
            allViolations.putAll(ArchUnitSecurityRules.runChecks(projectRoot));
            
            // Repository rules
            allViolations.putAll(ArchUnitRepositoryRules.runChecks(projectRoot));
            
            // Architecture rules
            allViolations.putAll(ArchUnitArchitectureRules.runChecks(projectRoot));

            // Calculate counts
            Map<String, Integer> violationCounts = allViolations.entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                    Map.Entry::getKey,
                    e -> e.getValue().size()
                ));

            int totalViolations = violationCounts.values().stream().mapToInt(Integer::intValue).sum();

            return new ArchUnitResult(
                projectRoot.toString(),
                totalViolations == 0,
                totalViolations,
                allViolations,
                violationCounts,
                System.currentTimeMillis() - start
            );

        } catch (Exception e) {
            return new ArchUnitResult(
                projectRoot.toString(),
                false,
                -1,
                Map.of("error", List.of(e.getMessage())),
                Map.of("error", -1),
                System.currentTimeMillis() - start
            );
        }
    }

    /**
     * Run specific rule category.
     */
    public ArchUnitResult analyzeCategory(Path projectRoot, String category) {
        long start = System.currentTimeMillis();
        
        try {
            Map<String, List<String>> violations = switch (category.toLowerCase()) {
                case "transaction" -> ArchUnitTransactionRules.runChecks(projectRoot);
                case "security" -> ArchUnitSecurityRules.runChecks(projectRoot);
                case "repository" -> ArchUnitRepositoryRules.runChecks(projectRoot);
                case "architecture" -> ArchUnitArchitectureRules.runChecks(projectRoot);
                default -> Map.of("error", List.of("Unknown category: " + category));
            };

            Map<String, Integer> violationCounts = violations.entrySet().stream()
                .collect(java.util.stream.Collectors.toMap(
                    Map.Entry::getKey,
                    e -> e.getValue().size()
                ));

            int totalViolations = violationCounts.values().stream().mapToInt(Integer::intValue).sum();

            return new ArchUnitResult(
                projectRoot.toString(),
                totalViolations == 0,
                totalViolations,
                violations,
                violationCounts,
                System.currentTimeMillis() - start
            );

        } catch (Exception e) {
            return new ArchUnitResult(
                projectRoot.toString(),
                false,
                -1,
                Map.of("error", List.of(e.getMessage())),
                Map.of("error", -1),
                System.currentTimeMillis() - start
            );
        }
    }

    public String toJson(ArchUnitResult result) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            ObjectNode root = mapper.createObjectNode();
            root.put("schemaVersion", result.schemaVersion());
            root.put("projectRoot", result.projectRoot());
            root.put("success", result.success());
            root.put("totalViolations", result.totalViolations());
            root.put("durationMs", result.durationMs());

            ObjectNode violationsNode = mapper.createObjectNode();
            result.violationsByRule().forEach((rule, violations) -> {
                ArrayNode arr = mapper.createArrayNode();
                violations.forEach(arr::add);
                violationsNode.set(rule, arr);
            });
            root.set("violationsByRule", violationsNode);

            ObjectNode countsNode = mapper.createObjectNode();
            result.violationCounts().forEach(countsNode::put);
            root.set("violationCounts", countsNode);

            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
        } catch (Exception e) {
            return "{\"error\": \"" + e.getMessage() + "\"}";
        }
    }

    public String toSummary(ArchUnitResult result) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== ArchUnit Analysis Report ===\n");
        sb.append("Project: ").append(result.projectRoot()).append("\n");
        sb.append("Success: ").append(result.success() ? "YES" : "NO").append("\n");
        sb.append("Total Violations: ").append(result.totalViolations()).append("\n");
        sb.append("Duration: ").append(result.durationMs()).append(" ms\n\n");

        if (result.totalViolations() == 0) {
            sb.append("✅ All architecture rules passed!\n");
            return sb.toString();
        }

        sb.append("Violations by Rule:\n");
        result.violationsByRule().forEach((rule, violations) -> {
            if (!violations.isEmpty()) {
                sb.append("  ").append(rule).append(" (").append(violations.size()).append("):\n");
                violations.stream().limit(5).forEach(v -> 
                    sb.append("    - ").append(v).append("\n")
                );
                if (violations.size() > 5) {
                    sb.append("    ... and ").append(violations.size() - 5).append(" more\n");
                }
            }
        });

        return sb.toString();
    }
}