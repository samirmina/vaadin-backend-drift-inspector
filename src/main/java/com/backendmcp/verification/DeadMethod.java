package com.backendmcp.verification;

public record DeadMethod(
    String fullClassName,
    String methodName,
    String methodDescriptor,
    int missedInstructions
) {
    public String toSummary() {
        return String.format("%s.%s%s (missed: %d)", fullClassName, methodName, methodDescriptor, missedInstructions);
    }
}