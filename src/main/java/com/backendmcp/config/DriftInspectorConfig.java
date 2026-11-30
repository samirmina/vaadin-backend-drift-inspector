package com.backendmcp.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.*;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class DriftInspectorConfig {
    
    public static class ExcludeConfig {
        public List<String> paths = Arrays.asList(
            "**/actuator/**", "**/health/**", "**/metrics/**",
            "**/swagger/**", "**/api-docs/**", "**/h2-console/**"
        );
        public List<String> methods = Arrays.asList(
            "count*", "findById", "findAll*", "search", "exists*"
        );
        public List<String> fields = Arrays.asList(
            "version", "createdAt", "updatedAt", "password", "secret", "token"
        );
    }

    public static class SeverityConfig {
        public String ENTITY_FIELD = "MEDIUM";
        public String ORPHANED_BINDING = "CRITICAL";
        public String SERVICE_METHOD = "MEDIUM";
        public String CONTROLLER_ENDPOINT = "HIGH";
    }

    public static class OutputConfig {
        public String file = "drift-report.json";
        public String format = "JSON";
        public boolean prettyPrint = true;
    }

    public static class AnnotationConfig {
        public boolean enabled = true;
        public String className = "com.backendmcp.annotation.NeedsVaadinView";
    }

    public static class CoverageThresholdConfig {
        public double minLineCoveragePercent = 99.9;
        public double minBranchCoveragePercent = 99.9;
        public double minMethodCoveragePercent = 99.9;
        public double minClassCoveragePercent = 99.9;
        public boolean enforceCoverageGate = false;
    }

    public static class PrecisionConfig {
        /** Minimum severity to include: INFO, LOW, MEDIUM, HIGH, CRITICAL. Default INFO (include all). */
        public String minSeverity = "INFO";
        /** Minimum confidence to include: LOW, MEDIUM, HIGH. Default LOW (include all). */
        public String minConfidence = "LOW";
        /** If non-empty, only findings whose ruleId is in this list are included. */
        public List<String> includeRuleIds = new ArrayList<>();
        /** Findings whose ruleId is in this list are excluded. */
        public List<String> excludeRuleIds = new ArrayList<>();
    }

    public ExcludeConfig exclude = new ExcludeConfig();
    public SeverityConfig severity = new SeverityConfig();
    public OutputConfig output = new OutputConfig();
    public AnnotationConfig annotation = new AnnotationConfig();
    public CoverageThresholdConfig coverageThreshold = new CoverageThresholdConfig();
    public PrecisionConfig precision = new PrecisionConfig();

    public static DriftInspectorConfig defaults() {
        return new DriftInspectorConfig();
    }
}