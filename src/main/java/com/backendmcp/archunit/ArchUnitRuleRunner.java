package com.backendmcp.archunit;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;

/**
 * Utility class to run ArchUnit rules against a target project.
 */
public final class ArchUnitRuleRunner {

    private ArchUnitRuleRunner() {}

    /**
     * Imports classes from the given project root path.
     * Excludes test classes and generated code.
     */
    public static JavaClasses importClasses(Path projectRoot) {
        Path targetClasses = projectRoot.resolve("target").resolve("classes");
        if (!targetClasses.toFile().exists()) {
            targetClasses = projectRoot.resolve("build").resolve("classes").resolve("java").resolve("main");
        }
        
        return new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_ARCHIVES)
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
            .importPath(targetClasses.toString());
    }

    /**
     * Runs a single ArchRule and returns violations as strings.
     */
    public static List<String> checkRule(JavaClasses classes, ArchRule rule, String ruleName) {
        List<String> violations = new ArrayList<>();
        try {
            var result = rule.evaluate(classes);
            if (result.hasViolation()) {
                try {
                    var violationsMethod = result.getClass().getMethod("getViolations");
                    var violationsCollection = (Iterable<?>) violationsMethod.invoke(result);
                    for (var violation : violationsCollection) {
                        var msgMethod = violation.getClass().getMethod("getMessage");
                        violations.add((String) msgMethod.invoke(violation));
                    }
                } catch (Exception e1) {
                    try {
                        var violationsMethod = result.getClass().getMethod("violations");
                        var violationsStream = (java.util.stream.Stream<?>) violationsMethod.invoke(result);
                        violationsStream.forEach(v -> {
                            try {
                                var msgMethod = v.getClass().getMethod("getMessage");
                                violations.add((String) msgMethod.invoke(v));
                            } catch (Exception e) {
                                violations.add(v.toString());
                            }
                        });
                    } catch (Exception e2) {
                        String resultStr = result.toString();
                        if (resultStr != null && !resultStr.isEmpty() && !resultStr.equals("EvaluationResult")) {
                            violations.add(resultStr);
                        } else {
                            violations.add("Rule violated: " + ruleName);
                        }
                    }
                }
            }
        } catch (Exception e) {
            violations.add("Error evaluating rule '" + ruleName + "': " + e.getMessage());
        }
        return violations;
    }

    /**
     * Runs multiple rules and returns a summary map.
     */
    public static Map<String, List<String>> checkRules(JavaClasses classes, Map<String, ArchRule> rules) {
        Map<String, List<String>> results = new HashMap<>();
        for (var entry : rules.entrySet()) {
            results.put(entry.getKey(), checkRule(classes, entry.getValue(), entry.getKey()));
        }
        return results;
    }

    /**
     * Checks if there are any violations across all rules.
     */
    public static boolean hasViolations(Map<String, List<String>> results) {
        return results.values().stream().anyMatch(list -> !list.isEmpty());
    }

    /**
     * Gets total violation count.
     */
    public static int totalViolations(Map<String, List<String>> results) {
        return results.values().stream().mapToInt(List::size).sum();
    }
}