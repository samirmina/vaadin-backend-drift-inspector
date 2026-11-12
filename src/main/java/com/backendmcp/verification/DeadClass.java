package com.backendmcp.verification;

public record DeadClass(
    String fullClassName,
    String packageName,
    String simpleName,
    int missedInstructions,
    int coveredInstructions
) {
    public String toSummary() {
        return String.format("%s (missed: %d, covered: %d)", fullClassName, missedInstructions, coveredInstructions);
    }
}