package com.backendmcp.verification;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

public record DeadMethod(
    String fullClassName,
    String methodName,
    String methodDescriptor,
    int missedInstructions,
    String confidence,
    String ruleId,
    List<String> evidence,
    Map<String, String> metadata
) {
    public DeadMethod(String fullClassName, String methodName, String methodDescriptor, int missedInstructions) {
        this(fullClassName, methodName, methodDescriptor, missedInstructions,
                "HIGH", "DEAD_METHOD", List.of(), Map.of());
    }

    public DeadMethod {
        confidence = (confidence == null || confidence.isBlank()) ? "HIGH" : confidence;
        ruleId = (ruleId == null || ruleId.isBlank()) ? "DEAD_METHOD" : ruleId;
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public String toSummary() {
        return String.format("%s.%s%s (missed: %d)", fullClassName, methodName, methodDescriptor, missedInstructions);
    }
}
