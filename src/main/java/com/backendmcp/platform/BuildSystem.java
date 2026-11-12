package com.backendmcp.platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

public enum BuildSystem {
    MAVEN("pom.xml", "mvn"),
    GRADLE_KOTLIN_DSL("build.gradle.kts", "gradle"),
    GRADLE_GROOVY_DSL("build.gradle", "gradle"),
    UNKNOWN("", "");

    private final String markerFile;
    private final String command;

    BuildSystem(String markerFile, String command) {
        this.markerFile = markerFile;
        this.command = command;
    }

    public String getMarkerFile() { return markerFile; }
    public String getCommand() { return command; }

    public static BuildSystem detect(Path projectRoot) {
        if (Files.exists(projectRoot.resolve("pom.xml"))) {
            return MAVEN;
        }
        if (Files.exists(projectRoot.resolve("build.gradle.kts"))) {
            return GRADLE_KOTLIN_DSL;
        }
        if (Files.exists(projectRoot.resolve("build.gradle"))) {
            return GRADLE_GROOVY_DSL;
        }
        return UNKNOWN;
    }

    public static Optional<BuildSystem> detectOrNone(Path projectRoot) {
        BuildSystem detected = detect(projectRoot);
        return detected == UNKNOWN ? Optional.empty() : Optional.of(detected);
    }
}