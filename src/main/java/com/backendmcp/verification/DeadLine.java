package com.backendmcp.verification;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

public record DeadLine(
    String fullClassName,
    int lineNumber,
    String confidence,
    String ruleId,
    List<String> evidence,
    Map<String, String> metadata
) {
    public DeadLine(String fullClassName, int lineNumber) {
        this(fullClassName, lineNumber, "HIGH", "DEAD_LINE", List.of(), Map.of());
    }

    public DeadLine {
        confidence = (confidence == null || confidence.isBlank()) ? "HIGH" : confidence;
        ruleId = (ruleId == null || ruleId.isBlank()) ? "DEAD_LINE" : ruleId;
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public String toSummary() {
        return String.format("%s:%d", fullClassName, lineNumber);
    }
}
