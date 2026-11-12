package com.backendmcp.platform;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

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
    public static BuildResult failure(Path projectRoot, BuildSystem buildSystem, String error, Duration duration) {
        return new BuildResult(false, -1, "", error, duration, projectRoot, buildSystem, List.of(), List.of(), Map.of());
    }

    public static BuildResult success(Path projectRoot, BuildSystem buildSystem, String stdout, String stderr, Duration duration, List<String> compiledClasses, List<String> testClasses) {
        return new BuildResult(true, 0, stdout, stderr, duration, projectRoot, buildSystem, compiledClasses, testClasses, Map.of());
    }
}