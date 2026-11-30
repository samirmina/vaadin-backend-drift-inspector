package com.backendmcp.platform;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BuildResult(
    boolean success,
    int exitCode,
    String stdout,
    String stderr,
    Duration duration,
    Path projectRoot,
    BuildSystem buildSystem,
    List<String> compiledClasses,
    List<String> testClasses,
    Map<String, String> properties
) {
    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public static BuildResult failure(Path projectRoot, BuildSystem buildSystem, String error, Duration duration) {
        return new BuildResult(false, -1, "", error, duration, projectRoot, buildSystem, List.of(), List.of(), Map.of());
    }

    public static BuildResult success(Path projectRoot, BuildSystem buildSystem, String stdout, String stderr, Duration duration, List<String> compiledClasses, List<String> testClasses) {
        return new BuildResult(true, 0, stdout, stderr, duration, projectRoot, buildSystem, compiledClasses, testClasses, Map.of());
    }

    public String toSummary() {
        return "Build Result (schema " + schemaVersion() + "): " + (success ? "SUCCESS" : "FAILURE") +
                ", exit=" + exitCode + ", compiled=" + compiledClasses.size() + ", tests=" + testClasses.size() +
                ", duration=" + (duration == null ? "n/a" : duration.toMillis() + "ms");
    }
}