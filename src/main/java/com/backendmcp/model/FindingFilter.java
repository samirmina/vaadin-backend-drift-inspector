package com.backendmcp.model;

import com.backendmcp.config.DriftInspectorConfig;
import java.util.*;

public final class FindingFilter {
    private static final Map<String, Integer> SEVERITY_RANK = Map.of(
            "INFO", 0, "LOW", 1, "MEDIUM", 2, "HIGH", 3, "CRITICAL", 4);
    private static final Map<String, Integer> CONFIDENCE_RANK = Map.of(
            "LOW", 0, "MEDIUM", 1, "HIGH", 2);

    private FindingFilter() {}

    public static boolean include(String severity, String confidence, String ruleId, DriftInspectorConfig config) {
        if (config == null || config.precision == null) return true;
        DriftInspectorConfig.PrecisionConfig p = config.precision;
        if (!meetsMin(severity, p.minSeverity, SEVERITY_RANK)) return false;
        if (!meetsMin(confidence, p.minConfidence, CONFIDENCE_RANK)) return false;
        if (ruleId != null && p.excludeRuleIds != null && p.excludeRuleIds.contains(ruleId)) return false;
        if (p.includeRuleIds != null && !p.includeRuleIds.isEmpty()) {
            return ruleId != null && p.includeRuleIds.contains(ruleId);
        }
        return true;
    }

    private static boolean meetsMin(String value, String min, Map<String, Integer> ranks) {
        int v = ranks.getOrDefault(value == null ? "" : value.toUpperCase(Locale.ROOT), 0);
        int m = ranks.getOrDefault(min == null ? "" : min.toUpperCase(Locale.ROOT), 0);
        return v >= m;
    }

    public static <T> List<T> filter(List<T> items, java.util.function.Function<T, String> severity,
                                     java.util.function.Function<T, String> confidence,
                                     java.util.function.Function<T, String> ruleId,
                                     DriftInspectorConfig config) {
        if (items == null) return List.of();
        if (config == null || config.precision == null) return items;
        List<T> out = new ArrayList<>();
        for (T item : items) {
            if (include(severity.apply(item), confidence.apply(item), ruleId.apply(item), config)) {
                out.add(item);
            }
        }
        return out;
    }
}
