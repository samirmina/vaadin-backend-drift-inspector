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
    Map<String, String> properties,
    List<TargetProject> subModules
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
        List<TargetProject> subModules = new ArrayList<>();

        if (bs == BuildSystem.MAVEN) {
            Path pom = absRoot.resolve("pom.xml");
            if (Files.exists(pom)) {
                try {
                    String content = Files.readString(pom);
                    name = extractMavenProperty(content, "artifactId", name);
                    version = extractMavenProperty(content, "version", version);
                    modules = extractMavenModules(content, absRoot);
                    subModules = discoverMavenSubModules(absRoot, content);
                } catch (Exception ignored) {}
            }
        } else if (bs == BuildSystem.GRADLE_KOTLIN_DSL || bs == BuildSystem.GRADLE_GROOVY_DSL) {
            Path gradle = absRoot.resolve(bs.getMarkerFile());
            if (Files.exists(gradle)) {
                try {
                    String content = Files.readString(gradle);
                    name = extractGradleProperty(content, "rootProject.name", name);
                    version = extractGradleProperty(content, "version", version);
                    subModules = discoverGradleSubModules(absRoot, content);
                } catch (Exception ignored) {}
            }
        }

        return Optional.of(new TargetProject(absRoot, bs, name, version, modules, properties, subModules));
    }

    private static String extractMavenProperty(String content, String prop, String defaultValue) {
        // First try to find property after </parent> tag (module's own property)
        String afterParentPattern = "(?s)</parent>\\s*<" + prop + ">([^<]+)</" + prop + ">";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(afterParentPattern).matcher(content);
        if (m.find()) {
            return m.group(1);
        }
        // Fallback: find first occurrence (for parent pom or poms without parent)
        String pattern = "<" + prop + ">([^<]+)</" + prop + ">";
        m = java.util.regex.Pattern.compile(pattern).matcher(content);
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

    private static List<TargetProject> discoverMavenSubModules(Path root, String parentPomContent) {
        List<TargetProject> discoveredSubModules = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("<module>([^<]+)</module>").matcher(parentPomContent);
        while (m.find()) {
            String moduleName = m.group(1);
            Path modulePom = root.resolve(moduleName).resolve("pom.xml");
            if (Files.exists(modulePom)) {
                try {
                    String moduleContent = Files.readString(modulePom);
                    String moduleArtifactId = extractMavenProperty(moduleContent, "artifactId", moduleName);
                    String moduleVersion = extractMavenProperty(moduleContent, "version", "unknown");
                    List<String> subModuleNames = extractMavenModules(moduleContent, root.resolve(moduleName));
                    List<TargetProject> nestedModules = discoverMavenSubModules(root.resolve(moduleName), moduleContent);
                    
                    discoveredSubModules.add(new TargetProject(
                        root.resolve(moduleName),
                        BuildSystem.MAVEN,
                        moduleArtifactId,
                        moduleVersion,
                        subModuleNames,
                        Map.of(),
                        nestedModules
                    ));
                } catch (Exception ignored) {}
            }
        }
        return discoveredSubModules;
    }

    private static List<TargetProject> discoverGradleSubModules(Path root, String settingsContent) {
        List<TargetProject> discoveredSubModules = new ArrayList<>();
        
        // Pattern 1: Groovy DSL include 'module' or include "module"
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("include\\s*[\"']([^\"']+)[\"']").matcher(settingsContent);
        while (m.find()) {
            addGradleSubModule(root, m.group(1), discoveredSubModules);
        }
        
        // Pattern 2: Kotlin DSL include("module") or include(":module")
        m = java.util.regex.Pattern.compile("include\\s*\\(\\s*[\"']([^\"']+)[\"']\\s*\\)").matcher(settingsContent);
        while (m.find()) {
            addGradleSubModule(root, m.group(1), discoveredSubModules);
        }
        
        return discoveredSubModules;
    }
    
    private static void addGradleSubModule(Path root, String projectPath, List<TargetProject> discoveredSubModules) {
        String normalizedPath = projectPath.replace(":", "/");
        Path projectDir = root.resolve(normalizedPath);
        Path buildFile = projectDir.resolve("build.gradle.kts");
        if (!Files.exists(buildFile)) {
            buildFile = projectDir.resolve("build.gradle");
        }
        if (Files.exists(buildFile)) {
            try {
                String content = Files.readString(buildFile);
                String moduleName = normalizedPath.replace("/", "-");
                String moduleVersion = extractGradleProperty(content, "version", "unknown");
                
                discoveredSubModules.add(new TargetProject(
                    projectDir,
                    BuildSystem.GRADLE_GROOVY_DSL, // Will be corrected by detect if needed
                    moduleName,
                    moduleVersion,
                    List.of(),
                    Map.of(),
                    new ArrayList<>()
                ));
            } catch (Exception ignored) {}
        }
    }

    private static String extractGradleProperty(String content, String prop, String defaultValue) {
        // Try Kotlin DSL first: rootProject.name = "foo" or version = "1.0"
        String kotlinPattern = prop + "\\s*=\\s*[\"']([^\"']+)[\"']";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(kotlinPattern).matcher(content);
        if (m.find()) {
            return m.group(1);
        }
        // Fallback to Groovy DSL: prop = "value" or prop: "value"
        String groovyPattern = prop + "\\s*[=:]\\s*[\"']([^\"']+)[\"']";
        m = java.util.regex.Pattern.compile(groovyPattern).matcher(content);
        return m.find() ? m.group(1) : defaultValue;
    }

    public ProjectBuilder builder() {
        return new ProjectBuilder(root, buildSystem);
    }

    public ProjectBuilder builder(Duration timeout) {
        return new ProjectBuilder(root, buildSystem, Map.of(), timeout);
    }

    public List<TargetProject> allProjects() {
        List<TargetProject> all = new ArrayList<>();
        all.add(this);
        for (TargetProject sub : subModules) {
            all.addAll(sub.allProjects());
        }
        return all;
    }

    public Optional<TargetProject> subModule(String name) {
        for (TargetProject sub : subModules) {
            if (sub.name().equals(name)) return Optional.of(sub);
            Optional<TargetProject> nested = sub.subModule(name);
            if (nested.isPresent()) return nested;
        }
        return Optional.empty();
    }
}