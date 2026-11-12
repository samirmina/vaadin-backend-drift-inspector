package com.backendmcp.docker;

import com.backendmcp.platform.TargetProject;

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
        System.out.println("[VaadinDockerTestRunner] Starting Docker test environment...");
        
        Path composeFile = project.root().resolve("docker/docker-compose.test.yml");
        if (!Files.exists(composeFile)) {
            System.err.println("[VaadinDockerTestRunner] Docker Compose file not found: " + composeFile);
            return false;
        }

        // Build images
        System.out.println("[VaadinDockerTestRunner] Building Docker images...");
        ProcessBuilder buildPb = new ProcessBuilder(
            "docker", "compose", "-f", composeFile.toString(), "build"
        );
        buildPb.directory(project.root().toFile());
        buildPb.redirectErrorStream(true);
        Process buildProcess = buildPb.start();
        captureOutput(buildProcess);
        int buildExit = buildProcess.waitFor();
        
        if (buildExit != 0) {
            System.err.println("[VaadinDockerTestRunner] Docker build failed");
            return false;
        }
        System.out.println("[VaadinDockerTestRunner] Build successful");

        // Start services
        System.out.println("[VaadinDockerTestRunner] Starting services...");
        ProcessBuilder upPb = new ProcessBuilder(
            "docker", "compose", "-f", composeFile.toString(), "up", "-d"
        );
        upPb.directory(project.root().toFile());
        upPb.redirectErrorStream(true);
        composeProcess = upPb.start();
        captureOutput(composeProcess);
        int upExit = composeProcess.waitFor();
        
        if (upExit != 0) {
            System.err.println("[VaadinDockerTestRunner] Docker compose up failed");
            return false;
        }
        
        System.out.println("[VaadinDockerTestRunner] Services started");
        return true;
    }

    /**
     * Waits for all services to be healthy.
     */
    public boolean waitForHealthy(Duration timeout) throws InterruptedException {
        System.out.println("[VaadinDockerTestRunner] Waiting for services to be healthy...");
        
        Instant deadline = Instant.now().plus(timeout);
        Map<String, Boolean> serviceHealth = new HashMap<>();
        serviceHealth.put("postgres", false);
        serviceHealth.put("spring-boot-app", false);
        
        while (Instant.now().isBefore(deadline)) {
            Map<String, Boolean> currentHealth = checkServiceHealth();
            
            boolean allHealthy = currentHealth.values().stream().allMatch(v -> v);
            if (allHealthy) {
                System.out.println("[VaadinDockerTestRunner] All services healthy");
                return true;
            }
            
            // Log progress
            String status = currentHealth.entrySet().stream()
                .map(e -> e.getKey() + "=" + (e.getValue() ? "healthy" : "unhealthy"))
                .reduce((a, b) -> a + ", " + b)
                .orElse("unknown");
            System.out.println("[VaadinDockerTestRunner] Service health: " + status);
            
            Thread.sleep(5000);
        }
        
        System.err.println("[VaadinDockerTestRunner] Timeout waiting for services to be healthy");
        return false;
    }

    private Map<String, Boolean> checkServiceHealth() {
        Map<String, Boolean> health = new HashMap<>();
        
        try {
            // Check postgres
            ProcessBuilder pgPb = new ProcessBuilder("docker", "compose", "-f", 
                project.root().resolve("docker/docker-compose.test.yml").toString(),
                "exec", "-T", "postgres", "pg_isready", "-U", "test_user", "-d", "vaadin_test");
            pgPb.directory(project.root().toFile());
            Process pgProcess = pgPb.start();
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
            Process sbProcess = sbPb.start();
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
        System.out.println("[VaadinDockerTestRunner] Running Vaadin Playwright tests...");
        
        ProcessBuilder pb = new ProcessBuilder(
            "docker", "compose", "-f", 
            project.root().resolve("docker/docker-compose.test.yml").toString(),
            "run", "--rm", "vaadin-test-runner"
        );
        pb.directory(project.root().toFile());
        pb.redirectErrorStream(true);
        Process testProcess = pb.start();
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
            System.out.println("[VaadinDockerTestRunner] Stopping environment...");
            try {
                Path composeFile = project.root().resolve("docker/docker-compose.test.yml");
                ProcessBuilder downPb = new ProcessBuilder(
                    "docker", "compose", "-f", composeFile.toString(), "down", "-v"
                );
                downPb.directory(project.root().toFile());
                Process downProcess = downPb.start();
                downProcess.waitFor(60, TimeUnit.SECONDS);
            } catch (Exception e) {
                System.err.println("[VaadinDockerTestRunner] Error stopping environment: " + e.getMessage());
            }
        }
    }

    private void captureOutput(Process process) {
        Thread outputThread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    logs.add(line);
                    System.out.println("[Docker] " + line);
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
    ) {}

    public record FullTestResult(
        boolean success,
        String message,
        Duration duration,
        List<String> logs
    ) {}
}