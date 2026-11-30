package com.backendmcp.verification;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;
import java.util.Map;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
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
    private final String confidence;
    private final String ruleId;
    private final List<String> evidence;
    private final Map<String, String> metadata;

    public VerificationIssue(Type type, String message, String location, String details, Severity severity) {
        this(type, message, location, details, severity, defaultConfidence(severity),
                type == null ? "VERIFICATION_ISSUE" : type.name(),
                List.of(), Map.of());
    }

    public VerificationIssue(Type type, String message, String location, String details, Severity severity,
                             String confidence, String ruleId, List<String> evidence, Map<String, String> metadata) {
        this.type = type;
        this.message = message;
        this.location = location;
        this.details = details;
        this.severity = severity;
        this.confidence = confidence == null || confidence.isBlank() ? defaultConfidence(severity) : confidence;
        this.ruleId = ruleId == null || ruleId.isBlank() ? (type == null ? "VERIFICATION_ISSUE" : type.name()) : ruleId;
        this.evidence = evidence == null ? List.of() : List.copyOf(evidence);
        this.metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    private static String defaultConfidence(Severity severity) {
        if (severity == null) return "MEDIUM";
        return switch (severity) {
            case CRITICAL, HIGH -> "HIGH";
            case MEDIUM -> "MEDIUM";
            case LOW -> "LOW";
        };
    }

    public Type type() { return type; }
    public String message() { return message; }
    public String location() { return location; }
    public String details() { return details; }
    public Severity severity() { return severity; }
    public String confidence() { return confidence; }
    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public String ruleId() { return ruleId; }
    public List<String> evidence() { return evidence; }
    public Map<String, String> metadata() { return metadata; }

    @Override
    public String toString() {
        return "[" + severity + "] " + type + " at " + location + ": " + message + " (" + details + ")";
    }
}
