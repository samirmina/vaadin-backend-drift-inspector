package com.backendmcp.platform;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PlatformAnalysisResult(
    boolean success,
    String errorMessage,
    Map<String, Object> results,
    Duration duration,
    Optional<Path> reportPath
) {
    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public static PlatformAnalysisResult success(Map<String, Object> results, Duration duration) {
        return new PlatformAnalysisResult(true, null, results, duration, Optional.empty());
    }

    public static PlatformAnalysisResult failure(String errorMessage, Map<String, Object> results, Duration duration) {
        return new PlatformAnalysisResult(false, errorMessage, results, duration, Optional.empty());
    }

    public static PlatformAnalysisResult failure(String errorMessage, Duration duration) {
        return new PlatformAnalysisResult(false, errorMessage, Map.of(), duration, Optional.empty());
    }

    @SuppressWarnings("unchecked")
    public <T> Optional<T> getResult(String key) {
        return Optional.ofNullable((T) results.get(key));
    }

    public boolean hasResult(String key) {
        return results.containsKey(key);
    }

    public String toSummary() {
        return "Platform Analysis (schema " + schemaVersion() + "): " + (success ? "SUCCESS" : "FAILURE") +
                ", results=" + (results == null ? 0 : results.size()) +
                (errorMessage != null && !errorMessage.isBlank() ? ", error=" + errorMessage : "");
    }
}