package com.backendmcp.archunit;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.EvaluationResult;
import com.tngtech.archunit.lang.FailureReport;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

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
            EvaluationResult result = rule.evaluate(classes);
            if (result.hasViolation()) {
                FailureReport failureReport = result.getFailureReport();
                violations.addAll(failureReport.getDetails());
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