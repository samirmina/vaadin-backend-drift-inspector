package com.backendmcp.verification;

public record DeadLine(
    String fullClassName,
    int lineNumber
) {
    public String toSummary() {
        return String.format("%s:%d", fullClassName, lineNumber);
    }
}