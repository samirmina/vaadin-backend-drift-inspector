package com.backendmcp.tracing;

import com.backendmcp.platform.BuildResult;
import com.backendmcp.platform.ProjectBuilder;
import com.backendmcp.platform.TargetProject;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/**
 * Runs a target application with the tracing agent attached.
 * Can be used to trace method calls in a Spring Boot or Vaadin application.
 */
public class TracingRunner {

    private final Path targetProjectRoot;
    private final Path agentJar;
    private final Path outputFile;
    private final List<String> jvmArgs;
    private final Map<String, String> env;
    private final Duration timeout;

    public TracingRunner(Path targetProjectRoot, Path agentJar) {
        this(targetProjectRoot, agentJar, null, List.of(), Map.of(), Duration.ofMinutes(10));
    }

    public TracingRunner(Path targetProjectRoot, Path agentJar, Path outputFile, 
                         List<String> jvmArgs, Map<String, String> env, Duration timeout) {
        this.targetProjectRoot = targetProjectRoot.toAbsolutePath().normalize();
        this.agentJar = agentJar.toAbsolutePath().normalize();
        this.outputFile = outputFile != null ? outputFile.toAbsolutePath().normalize() : 
                          this.targetProjectRoot.resolve("tracing-output.jsonl");
        this.jvmArgs = jvmArgs != null ? new ArrayList<>(jvmArgs) : new ArrayList<>();
        this.env = env != null ? Map.copyOf(env) : Map.of();
        this.timeout = timeout != null ? timeout : Duration.ofMinutes(10);
    }

    public BuildResult runWithTracing(String mainClass, String... appArgs) {
        if (!Files.exists(agentJar)) {
            return BuildResult.failure(targetProjectRoot, com.backendmcp.platform.BuildSystem.UNKNOWN, 
                "Agent JAR not found: " + agentJar, Duration.ZERO);
        }

        // Build the project first
        Optional<TargetProject> projectOpt = TargetProject.discover(targetProjectRoot);
        if (projectOpt.isEmpty()) {
            return BuildResult.failure(targetProjectRoot, com.backendmcp.platform.BuildSystem.UNKNOWN, 
                "No recognized build system", Duration.ZERO);
        }

        TargetProject project = projectOpt.get();
        BuildResult buildResult = project.builder(timeout).compile();
        if (!buildResult.success()) {
            return buildResult;
        }

        // Find the classpath
        List<String> classpath = buildClasspath(project);
        if (classpath.isEmpty()) {
            return BuildResult.failure(targetProjectRoot, project.buildSystem(), 
                "Could not determine classpath", Duration.ZERO);
        }

        // Prepare agent arguments
        String agentArgs = "output=" + outputFile;
        
        // Build command
        List<String> command = new ArrayList<>();
        command.add(javaCommand());
        command.add("-javaagent:" + agentJar + "=" + agentArgs);
        command.add("-cp");
        command.add(String.join(File.pathSeparator, classpath));
        command.addAll(jvmArgs);
        command.add(mainClass);
        command.addAll(List.of(appArgs));

        // Execute
        return executeCommand(command);
    }

    public BuildResult runSpringBootWithTracing() {
        return runWithTracing("org.springframework.boot.loader.launch.JarLauncher");
    }

    public BuildResult runWithTracingAndJar(Path fatJar) {
        if (!Files.exists(fatJar)) {
            return BuildResult.failure(targetProjectRoot, com.backendmcp.platform.BuildSystem.UNKNOWN, 
                "Fat JAR not found: " + fatJar, Duration.ZERO);
        }

        String agentArgs = "output=" + outputFile;
        
        List<String> command = new ArrayList<>();
        command.add(javaCommand());
        command.add("-javaagent:" + agentJar + "=" + agentArgs);
        command.add("-jar");
        command.add(fatJar.toString());
        command.addAll(jvmArgs);

        return executeCommand(command);
    }

    private List<String> buildClasspath(TargetProject project) {
        List<String> cp = new ArrayList<>();
        
        // Add target/classes or build/classes
        Path classesDir = switch (project.buildSystem()) {
            case MAVEN -> targetProjectRoot.resolve("target/classes");
            case GRADLE_KOTLIN_DSL, GRADLE_GROOVY_DSL -> targetProjectRoot.resolve("build/classes/java/main");
            default -> null;
        };
        
        if (classesDir != null && Files.exists(classesDir)) {
            cp.add(classesDir.toString());
        }

        // Add dependencies from Maven/Gradle
        Path dependencyDir = switch (project.buildSystem()) {
            case MAVEN -> targetProjectRoot.resolve("target/dependency");
            case GRADLE_KOTLIN_DSL, GRADLE_GROOVY_DSL -> targetProjectRoot.resolve("build/libs");
            default -> null;
        };

        // For simplicity, use maven-dependency-plugin or gradle to copy deps
        // This is a simplified version - in practice you'd use the build tool to get the full classpath
        
        return cp;
    }

    private BuildResult executeCommand(List<String> command) {
        java.time.Instant start = java.time.Instant.now();
        StringBuilder stdout = new StringBuilder();
        StringBuilder stderr = new StringBuilder();

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(targetProjectRoot.toFile());
        pb.environment().putAll(env);

        try {
            Process process = pb.start();

            Thread stdoutThread = readStream(process.getInputStream(), stdout);
            Thread stderrThread = readStream(process.getErrorStream(), stderr);

            boolean finished = process.waitFor(timeout.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                return BuildResult.failure(targetProjectRoot, com.backendmcp.platform.BuildSystem.UNKNOWN, 
                    "Execution timeout after " + timeout, java.time.Duration.between(start, java.time.Instant.now()));
            }

            stdoutThread.join(1000);
            stderrThread.join(1000);
            int exitCode = process.exitValue();

            java.time.Duration duration = java.time.Duration.between(start, java.time.Instant.now());
            
            if (exitCode == 0) {
                return BuildResult.success(targetProjectRoot, com.backendmcp.platform.BuildSystem.UNKNOWN, 
                    stdout.toString(), stderr.toString(), duration, List.of(), List.of());
            } else {
                return BuildResult.failure(targetProjectRoot, com.backendmcp.platform.BuildSystem.UNKNOWN, 
                    stderr.toString(), duration);
            }
        } catch (IOException | InterruptedException e) {
            return BuildResult.failure(targetProjectRoot, com.backendmcp.platform.BuildSystem.UNKNOWN, 
                "Execution failed: " + e.getMessage(), java.time.Duration.between(start, java.time.Instant.now()));
        }
    }

    private Thread readStream(java.io.InputStream is, StringBuilder sb) {
        Thread t = new Thread(() -> {
            try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(is))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            } catch (IOException ignored) {}
        });
        t.start();
        return t;
    }

    private String javaCommand() {
        String path = env.getOrDefault("PATH", System.getenv().getOrDefault("PATH", ""));
        for (String dir : path.split(File.pathSeparator)) {
            if (dir == null || dir.isBlank()) continue;
            Path candidate = Path.of(dir, "java");
            if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) {
                return candidate.toString();
            }
        }
        return "java";
    }

    /**
     * Creates an agent JAR with the proper manifest.
     */
    public static Path createAgentJar(Path outputDir, String agentClass) throws IOException {
        Path agentJar = outputDir.resolve("tracing-agent.jar");
        
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(new Attributes.Name("Premain-Class"), agentClass);
        manifest.getMainAttributes().put(new Attributes.Name("Can-Retransform-Classes"), "true");
        manifest.getMainAttributes().put(new Attributes.Name("Can-Redefine-Classes"), "true");
        manifest.getMainAttributes().put(new Attributes.Name("Can-Set-Native-Method-Prefix"), "true");

        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(agentJar), manifest)) {
            // Add agent classes - in practice you'd add all compiled tracing classes
            // This is a placeholder - the actual JAR would be built by maven-shade-plugin
        }

        return agentJar;
    }

    public static class Builder {
        private Path targetProjectRoot;
        private Path agentJar;
        private Path outputFile;
        private List<String> jvmArgs = new ArrayList<>();
        private Map<String, String> env = new java.util.HashMap<>();
        private Duration timeout = Duration.ofMinutes(10);

        public Builder targetProjectRoot(Path root) {
            this.targetProjectRoot = root;
            return this;
        }

        public Builder agentJar(Path jar) {
            this.agentJar = jar;
            return this;
        }

        public Builder outputFile(Path file) {
            this.outputFile = file;
            return this;
        }

        public Builder jvmArgs(List<String> args) {
            this.jvmArgs = new ArrayList<>(args);
            return this;
        }

        public Builder env(Map<String, String> env) {
            this.env = new java.util.HashMap<>(env);
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }

        public TracingRunner build() {
            if (targetProjectRoot == null || agentJar == null) {
                throw new IllegalStateException("targetProjectRoot and agentJar are required");
            }
            return new TracingRunner(targetProjectRoot, agentJar, outputFile, jvmArgs, env, timeout);
        }
    }
}