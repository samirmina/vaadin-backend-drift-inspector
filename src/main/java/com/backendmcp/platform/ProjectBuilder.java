package com.backendmcp.platform;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class ProjectBuilder {

    private final Path projectRoot;
    private final BuildSystem buildSystem;
    private final Map<String, String> env;
    private final Duration timeout;

    public ProjectBuilder(Path projectRoot) {
        this(projectRoot, BuildSystem.detect(projectRoot), Map.of(), Duration.ofMinutes(10));
    }

    public ProjectBuilder(Path projectRoot, BuildSystem buildSystem) {
        this(projectRoot, buildSystem, Map.of(), Duration.ofMinutes(10));
    }

    public ProjectBuilder(Path projectRoot, BuildSystem buildSystem, Map<String, String> env, Duration timeout) {
        this.projectRoot = projectRoot.toAbsolutePath().normalize();
        this.buildSystem = buildSystem;
        this.env = env;
        this.timeout = timeout;
    }

    public BuildResult compile() {
        return executeBuild(java.util.Collections.singletonList(compileArgs()));
    }

    public BuildResult test() {
        return executeBuild(java.util.Collections.singletonList(testArgs()));
    }

    public BuildResult compileAndTest() {
        BuildResult compileResult = compile();
        if (!compileResult.success()) {
            return compileResult;
        }
        return test();
    }

    public BuildResult cleanCompile() {
        return executeBuild(new ArrayList<>(List.of(cleanArgs(), compileArgs())));
    }

    private String[] compileArgs() {
        return switch (buildSystem) {
            case MAVEN -> new String[]{"compile", "-DskipTests", "-q"};
            case GRADLE_KOTLIN_DSL, GRADLE_GROOVY_DSL -> new String[]{"compileJava", "--quiet"};
            default -> new String[]{};
        };
    }

    private String[] testArgs() {
        return switch (buildSystem) {
            case MAVEN -> new String[]{"test", "-q"};
            case GRADLE_KOTLIN_DSL, GRADLE_GROOVY_DSL -> new String[]{"test", "--quiet"};
            default -> new String[]{};
        };
    }

    private String[] cleanArgs() {
        return switch (buildSystem) {
            case MAVEN -> new String[]{"clean", "-q"};
            case GRADLE_KOTLIN_DSL, GRADLE_GROOVY_DSL -> new String[]{"clean", "--quiet"};
            default -> new String[]{};
        };
    }

    private BuildResult executeBuild(List<String[]> commands) {
        Instant start = Instant.now();
        StringBuilder stdout = new StringBuilder();
        StringBuilder stderr = new StringBuilder();
        int exitCode = 0;

        for (String[] args : commands) {
            List<String> fullCommand = new ArrayList<>();
            fullCommand.add(buildSystem.getCommand());
            fullCommand.addAll(List.of(args));

            ProcessBuilder pb = new ProcessBuilder(fullCommand);
            pb.directory(projectRoot.toFile());
            pb.environment().putAll(env);
            pb.redirectErrorStream(false);

            try {
                Process process = pb.start();

                Thread stdoutThread = readStream(process.getInputStream(), stdout);
                Thread stderrThread = readStream(process.getErrorStream(), stderr);

                boolean finished = process.waitFor(timeout.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
                if (!finished) {
                    process.destroyForcibly();
                    return BuildResult.failure(projectRoot, buildSystem, "Build timeout after " + timeout, Duration.between(start, Instant.now()));
                }

                stdoutThread.join(1000);
                stderrThread.join(1000);
                exitCode = process.exitValue();

                if (exitCode != 0) {
                    break;
                }
            } catch (IOException | InterruptedException e) {
                return BuildResult.failure(projectRoot, buildSystem, "Build execution failed: " + e.getMessage(), Duration.between(start, Instant.now()));
            }
        }

        Duration duration = Duration.between(start, Instant.now());
        if (exitCode == 0) {
            List<String> compiledClasses = findCompiledClasses();
            List<String> testClasses = findTestClasses();
            return BuildResult.success(projectRoot, buildSystem, stdout.toString(), stderr.toString(), duration, compiledClasses, testClasses);
        } else {
            return BuildResult.failure(projectRoot, buildSystem, stderr.toString(), duration);
        }
    }

    private Thread readStream(java.io.InputStream is, StringBuilder sb) {
        Thread t = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            } catch (IOException ignored) {}
        });
        t.start();
        return t;
    }

    private List<String> findCompiledClasses() {
        List<String> classes = new ArrayList<>();
        Path targetDir = switch (buildSystem) {
            case MAVEN -> projectRoot.resolve("target/classes");
            case GRADLE_KOTLIN_DSL, GRADLE_GROOVY_DSL -> projectRoot.resolve("build/classes/java/main");
            default -> null;
        };

        if (targetDir != null && Files.exists(targetDir)) {
            try (Stream<Path> stream = Files.walk(targetDir)) {
                classes = stream
                    .filter(p -> p.toString().endsWith(".class"))
                    .map(p -> targetDir.relativize(p).toString().replace('/', '.').replace("\\", ".").replace(".class", ""))
                    .collect(Collectors.toList());
            } catch (IOException ignored) {}
        }
        return classes;
    }

    private List<String> findTestClasses() {
        List<String> classes = new ArrayList<>();
        Path targetDir = switch (buildSystem) {
            case MAVEN -> projectRoot.resolve("target/test-classes");
            case GRADLE_KOTLIN_DSL, GRADLE_GROOVY_DSL -> projectRoot.resolve("build/classes/java/test");
            default -> null;
        };

        if (targetDir != null && Files.exists(targetDir)) {
            try (Stream<Path> stream = Files.walk(targetDir)) {
                classes = stream
                    .filter(p -> p.toString().endsWith(".class"))
                    .map(p -> targetDir.relativize(p).toString().replace('/', '.').replace("\\", ".").replace(".class", ""))
                    .collect(Collectors.toList());
            } catch (IOException ignored) {}
        }
        return classes;
    }

    public static Optional<ProjectBuilder> forProject(Path projectRoot) {
        return BuildSystem.detectOrNone(projectRoot).map(bs -> new ProjectBuilder(projectRoot, bs));
    }
}