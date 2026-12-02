package com.backendmcp.docker;

import com.backendmcp.platform.TargetProject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

/**
 * Validates and runs the Vaadin Docker test environment.
 * Manages Docker Compose lifecycle and runs Playwright tests against Vaadin views.
 */
public class VaadinDockerTestRunner {
    private static final Logger log = LoggerFactory.getLogger(VaadinDockerTestRunner.class);

    private final TargetProject project;
    private final DockerConfig config;
    private Process composeProcess;
    private final List<String> logs = Collections.synchronizedList(new ArrayList<>());

    public VaadinDockerTestRunner(TargetProject project, DockerConfig config) {
        this.project = project;
        this.config = config;
    }

    public VaadinDockerTestRunner(TargetProject project) {
        this(project, new DockerConfig());
    }

    /**
     * Starts the Docker Compose test environment.
     */
    public boolean startEnvironment() throws IOException, InterruptedException {
        log.info("[VaadinDockerTestRunner] Starting Docker test environment...");
        
        Path composeFile = project.root().resolve("docker/docker-compose.test.yml");
        if (!Files.exists(composeFile)) {
            log.warn("[VaadinDockerTestRunner] Docker Compose file not found: " + composeFile);
            return false;
        }

        // Build images
        log.info("[VaadinDockerTestRunner] Building Docker images...");
        ProcessBuilder buildPb = new ProcessBuilder(
            "docker", "compose", "-f", composeFile.toString(), "build"
        );
        buildPb.directory(project.root().toFile());
        buildPb.redirectErrorStream(true);
        Process buildProcess = startProcess(buildPb);
        captureOutput(buildProcess);
        int buildExit = buildProcess.waitFor();
        
        if (buildExit != 0) {
            log.warn("[VaadinDockerTestRunner] Docker build failed");
            return false;
        }
        log.info("[VaadinDockerTestRunner] Build successful");

        // Start services
        log.info("[VaadinDockerTestRunner] Starting services...");
        ProcessBuilder upPb = new ProcessBuilder(
            "docker", "compose", "-f", composeFile.toString(), "up", "-d"
        );
        upPb.directory(project.root().toFile());
        upPb.redirectErrorStream(true);
        composeProcess = startProcess(upPb);
        captureOutput(composeProcess);
        int upExit = composeProcess.waitFor();
        
        if (upExit != 0) {
            log.warn("[VaadinDockerTestRunner] Docker compose up failed");
            return false;
        }
        
        log.info("[VaadinDockerTestRunner] Services started");
        return true;
    }

    /**
     * Waits for all services to be healthy.
     */
    public boolean waitForHealthy(Duration timeout) throws InterruptedException {
        log.info("[VaadinDockerTestRunner] Waiting for services to be healthy...");
        
        Instant deadline = Instant.now().plus(timeout);
        Map<String, Boolean> serviceHealth = new HashMap<>();
        serviceHealth.put("postgres", false);
        serviceHealth.put("spring-boot-app", false);
        
        while (Instant.now().isBefore(deadline)) {
            Map<String, Boolean> currentHealth = checkServiceHealth();
            
            boolean allHealthy = currentHealth.values().stream().allMatch(v -> v);
            if (allHealthy) {
                log.info("[VaadinDockerTestRunner] All services healthy");
                return true;
            }
            
            // Log progress
            String status = currentHealth.entrySet().stream()
                .map(e -> e.getKey() + "=" + (e.getValue() ? "healthy" : "unhealthy"))
                .reduce((a, b) -> a + ", " + b)
                .orElse("unknown");
            log.info("[VaadinDockerTestRunner] Service health: " + status);
            
            long remainingMs = Duration.between(Instant.now(), deadline).toMillis();
            if (remainingMs <= 0) break;
            Thread.sleep(Math.min(5000L, remainingMs));
        }
        
        log.warn("[VaadinDockerTestRunner] Timeout waiting for services to be healthy");
        return false;
    }

    protected Map<String, Boolean> checkServiceHealth() {
        Map<String, Boolean> health = new HashMap<>();
        
        try {
            // Check postgres
            ProcessBuilder pgPb = new ProcessBuilder("docker", "compose", "-f", 
                project.root().resolve("docker/docker-compose.test.yml").toString(),
                "exec", "-T", "postgres", "pg_isready", "-U", "test_user", "-d", "vaadin_test");
            pgPb.directory(project.root().toFile());
            Process pgProcess = startProcess(pgPb);
            pgProcess.waitFor(5, TimeUnit.SECONDS);
            health.put("postgres", pgProcess.exitValue() == 0);
        } catch (Exception e) {
            health.put("postgres", false);
        }
        
        try {
            // Check spring-boot-app health endpoint
            ProcessBuilder sbPb = new ProcessBuilder("docker", "compose", "-f",
                project.root().resolve("docker/docker-compose.test.yml").toString(),
                "exec", "-T", "spring-boot-app", "curl", "-f", "-s", "http://localhost:8080/health");
            sbPb.directory(project.root().toFile());
            Process sbProcess = startProcess(sbPb);
            sbProcess.waitFor(5, TimeUnit.SECONDS);
            health.put("spring-boot-app", sbProcess.exitValue() == 0);
        } catch (Exception e) {
            health.put("spring-boot-app", false);
        }
        
        return health;
    }

    /**
     * Runs Vaadin Playwright tests.
     */
    public TestRunResult runVaadinTests() throws IOException, InterruptedException {
        log.info("[VaadinDockerTestRunner] Running Vaadin Playwright tests...");
        
        ProcessBuilder pb = new ProcessBuilder(
            "docker", "compose", "-f", 
            project.root().resolve("docker/docker-compose.test.yml").toString(),
            "run", "--rm", "vaadin-test-runner"
        );
        pb.directory(project.root().toFile());
        pb.redirectErrorStream(true);
        Process testProcess = startProcess(pb);
        captureOutput(testProcess);
        
        int exitCode = testProcess.waitFor();
        
        return new TestRunResult(
            exitCode == 0,
            new ArrayList<>(logs),
            exitCode
        );
    }

    /**
     * Runs all tests in the Docker environment.
     */
    public FullTestResult runAllTests() throws IOException, InterruptedException {
        Instant start = Instant.now();
        boolean envStarted = startEnvironment();
        
        if (!envStarted) {
            return new FullTestResult(false, "Failed to start environment", Duration.between(start, Instant.now()), new ArrayList<>());
        }
        
        boolean healthy = waitForHealthy(Duration.ofMinutes(5));
        if (!healthy) {
            stopEnvironment();
            return new FullTestResult(false, "Services not healthy", Duration.between(start, Instant.now()), new ArrayList<>());
        }
        
        TestRunResult testResult = runVaadinTests();
        stopEnvironment();
        
        return new FullTestResult(
            testResult.success(),
            testResult.success() ? "All tests passed" : "Tests failed with exit code " + testResult.exitCode(),
            Duration.between(start, Instant.now()),
            testResult.logs()
        );
    }

    /**
     * Stops the Docker Compose environment.
     */
    public void stopEnvironment() {
        if (composeProcess != null && composeProcess.isAlive()) {
            log.info("[VaadinDockerTestRunner] Stopping environment...");
            try {
                Path composeFile = project.root().resolve("docker/docker-compose.test.yml");
                ProcessBuilder downPb = new ProcessBuilder(
                    "docker", "compose", "-f", composeFile.toString(), "down", "-v"
                );
                downPb.directory(project.root().toFile());
                Process downProcess = startProcess(downPb);
                downProcess.waitFor(60, TimeUnit.SECONDS);
            } catch (Exception e) {
                log.warn("[VaadinDockerTestRunner] Error stopping environment: " + e.getMessage());
            }
        }
    }

    protected Process startProcess(ProcessBuilder pb) throws IOException {
        return pb.start();
    }

    private void captureOutput(Process process) {
        Thread outputThread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    logs.add(line);
                    log.debug("[Docker] {}", line);
                }
            } catch (IOException e) {
                // Ignore
            }
        });
        outputThread.setDaemon(true);
        outputThread.start();
    }

    public record DockerConfig(
        int healthCheckIntervalSeconds,
        int startupTimeoutMinutes
    ) {
        public DockerConfig() {
            this(10, 5);
        }
    }

    public record TestRunResult(
        boolean success,
        List<String> logs,
        int exitCode
    ) {
        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }
        public String toSummary() { return "TestRunResult[schemaVersion=2.0, success=" + success + ", exitCode=" + exitCode + "]"; }
    }

    public record FullTestResult(
        boolean success,
        String message,
        Duration duration,
        List<String> logs
    ) {
        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }
        public String toSummary() { return "FullTestResult[schemaVersion=2.0, success=" + success + ", duration=" + duration + "]"; }
    }
}