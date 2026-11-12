package com.backendmcp.verification;

public class VerificationIssue {

    public enum Type {
        MISSING_VIEW_FOR_ENDPOINT,
        MISSING_ENDPOINT_FOR_VIEW,
        NAVIGATION_TARGET_MISSING,
        SECURITY_MISMATCH,
        ROLE_MISMATCH,
        PATH_VARIABLE_MISMATCH,
        PARAMETER_MISMATCH,
        RETURN_TYPE_MISMATCH
    }

    public enum Severity {
        CRITICAL, HIGH, MEDIUM, LOW
    }

    private final Type type;
    private final String message;
    private final String location;
    private final String details;
    private final Severity severity;

    public VerificationIssue(Type type, String message, String location, String details, Severity severity) {
        this.type = type;
        this.message = message;
        this.location = location;
        this.details = details;
        this.severity = severity;
    }

    public Type type() { return type; }
    public String message() { return message; }
    public String location() { return location; }
    public String details() { return details; }
    public Severity severity() { return severity; }

    @Override
    public String toString() {
        return "[" + severity + "] " + type + " at " + location + ": " + message + " (" + details + ")";
    }
}