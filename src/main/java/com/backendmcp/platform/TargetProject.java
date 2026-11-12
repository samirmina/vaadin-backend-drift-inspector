package com.backendmcp.platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ArrayList;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

public record TargetProject(
    Path root,
    BuildSystem buildSystem,
    String name,
    String version,
    List<String> modules,
    Map<String, String> properties
) {
    public static Optional<TargetProject> discover(Path root) {
        Path absRoot = root.toAbsolutePath().normalize();
        BuildSystem bs = BuildSystem.detect(absRoot);
        if (bs == BuildSystem.UNKNOWN) {
            return Optional.empty();
        }

        String name = absRoot.getFileName().toString();
        String version = "unknown";
        List<String> modules = List.of();
        Map<String, String> properties = Map.of();

        // Try to extract name/version from build file
        if (bs == BuildSystem.MAVEN) {
            Path pom = absRoot.resolve("pom.xml");
            if (Files.exists(pom)) {
                try {
                    String content = Files.readString(pom);
                    name = extractMavenProperty(content, "artifactId", name);
                    version = extractMavenProperty(content, "version", version);
                    modules = extractMavenModules(content, absRoot);
                } catch (Exception ignored) {}
            }
        } else if (bs == BuildSystem.GRADLE_KOTLIN_DSL || bs == BuildSystem.GRADLE_GROOVY_DSL) {
            Path gradle = absRoot.resolve(bs.getMarkerFile());
            if (Files.exists(gradle)) {
                try {
                    String content = Files.readString(gradle);
                    name = extractGradleProperty(content, "rootProject.name", name);
                    version = extractGradleProperty(content, "version", version);
                } catch (Exception ignored) {}
            }
        }

        return Optional.of(new TargetProject(absRoot, bs, name, version, modules, properties));
    }

    private static String extractMavenProperty(String content, String prop, String defaultValue) {
        String pattern = "<" + prop + ">([^<]+)</" + prop + ">";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(pattern).matcher(content);
        return m.find() ? m.group(1) : defaultValue;
    }

    private static List<String> extractMavenModules(String content, Path root) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("<module>([^<]+)</module>").matcher(content);
        List<String> modules = new java.util.ArrayList<>();
        while (m.find()) {
            Path modulePath = root.resolve(m.group(1)).resolve("pom.xml");
            if (Files.exists(modulePath)) {
                modules.add(m.group(1));
            }
        }
        return modules;
    }

    private static String extractGradleProperty(String content, String prop, String defaultValue) {
        String pattern = prop + "\\s*[=:]\\s*[\"']([^\"']+)[\"']";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(pattern).matcher(content);
        return m.find() ? m.group(1) : defaultValue;
    }

    public ProjectBuilder builder() {
        return new ProjectBuilder(root, buildSystem);
    }

    public ProjectBuilder builder(Duration timeout) {
        return new ProjectBuilder(root, buildSystem, Map.of(), timeout);
    }
}