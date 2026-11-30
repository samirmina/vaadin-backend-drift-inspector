package com.backendmcp.verification;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

public record DeadClass(
    String fullClassName,
    String packageName,
    String simpleName,
    int missedInstructions,
    int coveredInstructions,
    String confidence,
    String ruleId,
    List<String> evidence,
    Map<String, String> metadata
) {
    public DeadClass(String fullClassName, String packageName, String simpleName, int missedInstructions, int coveredInstructions) {
        this(fullClassName, packageName, simpleName, missedInstructions, coveredInstructions,
                "HIGH", "DEAD_CLASS", List.of(), Map.of());
    }

    public DeadClass {
        confidence = (confidence == null || confidence.isBlank()) ? "HIGH" : confidence;
        ruleId = (ruleId == null || ruleId.isBlank()) ? "DEAD_CLASS" : ruleId;
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public String toSummary() {
        return String.format("%s (missed: %d, covered: %d)", fullClassName, missedInstructions, coveredInstructions);
    }
}
