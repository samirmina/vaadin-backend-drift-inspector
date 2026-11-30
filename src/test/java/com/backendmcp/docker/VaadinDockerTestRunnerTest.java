package com.backendmcp.docker;

import com.backendmcp.platform.BuildSystem;
import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class VaadinDockerTestRunnerTest {

    @TempDir
    Path tempDir;

    private TargetProject project() {
        return new TargetProject(tempDir, BuildSystem.MAVEN, "p", "1.0.0", List.of(), Map.of(), List.of());
    }

    static class FakeProcess extends Process {
        private final int exit;
        private final InputStream in;
        private final boolean waitForResult;
        FakeProcess(int exit, String output) { this(exit, output, true); }
        FakeProcess(int exit, String output, boolean waitForResult) {
            this.exit = exit;
            this.in = new ByteArrayInputStream(output.getBytes());
            this.waitForResult = waitForResult;
        }
        @Override public OutputStream getOutputStream() { return OutputStream.nullOutputStream(); }
        @Override public InputStream getInputStream() { return in; }
        @Override public InputStream getErrorStream() { return InputStream.nullInputStream(); }
        @Override public int waitFor() { return exit; }
        @Override public boolean waitFor(long timeout, TimeUnit unit) { return waitForResult; }
        @Override public int exitValue() { return exit; }
        @Override public void destroy() {}
        @Override public Process destroyForcibly() { return this; }
        @Override public boolean isAlive() { return false; }
    }

    static class ScriptedRunner extends VaadinDockerTestRunner {
        final Deque<Process> processes = new ArrayDeque<>();
        int started;
        ScriptedRunner(TargetProject project) { super(project); }
        void add(Process p) { processes.add(p); }
        @Override protected Process startProcess(ProcessBuilder pb) {
            started++;
            if (processes.isEmpty()) return new FakeProcess(0, "");
            return processes.removeFirst();
        }
    }

    @Test
    void testRunnerConstructionWithNullProject() {
        VaadinDockerTestRunner runner = new VaadinDockerTestRunner(null);
        assertNotNull(runner);
    }

    @Test
    void testRunnerConstructionWithConfig() {
        VaadinDockerTestRunner runner = new VaadinDockerTestRunner(null, new VaadinDockerTestRunner.DockerConfig());
        assertNotNull(runner);
    }

    @Test
    void testDockerConfigRecord() {
        VaadinDockerTestRunner.DockerConfig config = new VaadinDockerTestRunner.DockerConfig(10, 5);
        assertEquals(10, config.healthCheckIntervalSeconds());
        assertEquals(5, config.startupTimeoutMinutes());
    }

    @Test
    void testDockerConfigDefaults() {
        VaadinDockerTestRunner.DockerConfig config = new VaadinDockerTestRunner.DockerConfig();
        assertEquals(10, config.healthCheckIntervalSeconds());
        assertEquals(5, config.startupTimeoutMinutes());
    }

    @Test
    void testDockerConfigEquals() {
        VaadinDockerTestRunner.DockerConfig c1 = new VaadinDockerTestRunner.DockerConfig(10, 5);
        VaadinDockerTestRunner.DockerConfig c2 = new VaadinDockerTestRunner.DockerConfig(10, 5);
        assertEquals(c1, c2);
        assertEquals(c1.hashCode(), c2.hashCode());
        assertEquals("DockerConfig[healthCheckIntervalSeconds=10, startupTimeoutMinutes=5]", c1.toString());
    }

    @Test
    void testTestRunResultRecord() {
        VaadinDockerTestRunner.TestRunResult result = new VaadinDockerTestRunner.TestRunResult(
                true, List.of("log1", "log2"), 0
        );
        assertTrue(result.success());
        assertEquals(2, result.logs().size());
        assertEquals(0, result.exitCode());
    }

    @Test
    void testFullTestResultRecord() {
        VaadinDockerTestRunner.FullTestResult result = new VaadinDockerTestRunner.FullTestResult(
                true, "Success", java.time.Duration.ofSeconds(30), List.of("log")
        );
        assertTrue(result.success());
        assertEquals("Success", result.message());
        assertEquals(30, result.duration().getSeconds());
        assertEquals(1, result.logs().size());
    }

    @Test
    void startEnvironment_falseWhenComposeMissing() throws Exception {
        ScriptedRunner runner = new ScriptedRunner(project());
        assertFalse(runner.startEnvironment());
        assertEquals(0, runner.started);
    }

    @Test
    void startEnvironment_falseWhenBuildFails() throws Exception {
        Files.createDirectories(tempDir.resolve("docker"));
        Files.writeString(tempDir.resolve("docker/docker-compose.test.yml"), "services: {}");
        ScriptedRunner runner = new ScriptedRunner(project());
        runner.add(new FakeProcess(1, "build failed"));
        assertFalse(runner.startEnvironment());
        assertEquals(1, runner.started);
    }

    @Test
    void startEnvironment_falseWhenUpFails() throws Exception {
        Files.createDirectories(tempDir.resolve("docker"));
        Files.writeString(tempDir.resolve("docker/docker-compose.test.yml"), "services: {}");
        ScriptedRunner runner = new ScriptedRunner(project());
        runner.add(new FakeProcess(0, "build ok"));
        runner.add(new FakeProcess(2, "up failed"));
        assertFalse(runner.startEnvironment());
        assertEquals(2, runner.started);
    }

    @Test
    void startEnvironment_trueWhenBuildAndUpSucceed() throws Exception {
        Files.createDirectories(tempDir.resolve("docker"));
        Files.writeString(tempDir.resolve("docker/docker-compose.test.yml"), "services: {}");
        ScriptedRunner runner = new ScriptedRunner(project());
        runner.add(new FakeProcess(0, "build ok"));
        runner.add(new FakeProcess(0, "up ok"));
        assertTrue(runner.startEnvironment());
        assertEquals(2, runner.started);
    }

    @Test
    void waitForHealthy_returnsTrueWhenBothHealthy() throws Exception {
        ScriptedRunner runner = new ScriptedRunner(project());
        runner.add(new FakeProcess(0, "pg ok"));
        runner.add(new FakeProcess(0, "app ok"));
        assertTrue(runner.waitForHealthy(Duration.ofSeconds(1)));
        assertEquals(2, runner.started);
    }

    @Test
    void waitForHealthy_returnsFalseOnTimeout() throws Exception {
        ScriptedRunner runner = new ScriptedRunner(project()) {
            @Override protected java.util.Map<String, Boolean> checkServiceHealth() {
                return java.util.Map.of("postgres", false, "spring-boot-app", false);
            }
        };
        assertFalse(runner.waitForHealthy(Duration.ofMillis(1)));
    }

    @Test
    void runVaadinTests_returnsResultAndLogs() throws Exception {
        ScriptedRunner runner = new ScriptedRunner(project());
        runner.add(new FakeProcess(0, "ok\nline2"));
        VaadinDockerTestRunner.TestRunResult result = runner.runVaadinTests();
        assertTrue(result.success());
        assertEquals(0, result.exitCode());
        var f = VaadinDockerTestRunner.class.getDeclaredField("logs");
        f.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> logs = (List<String>) f.get(runner);
        long deadline = System.currentTimeMillis() + 2000;
        while (logs.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.onSpinWait();
        }
        assertFalse(logs.isEmpty());
    }

    @Test
    void runAllTests_failsWhenStartFails() throws Exception {
        ScriptedRunner runner = new ScriptedRunner(project());
        VaadinDockerTestRunner.FullTestResult result = runner.runAllTests();
        assertFalse(result.success());
        assertEquals("Failed to start environment", result.message());
        assertNotNull(result.duration());
    }

    @Test
    void runAllTests_failsWhenUnhealthy() throws Exception {
        Files.createDirectories(tempDir.resolve("docker"));
        Files.writeString(tempDir.resolve("docker/docker-compose.test.yml"), "services: {}");
        ScriptedRunner runner = new ScriptedRunner(project()) {
            @Override protected Process startProcess(ProcessBuilder pb) {
                started++;
                return new FakeProcess(0, "ok");
            }
            @Override protected java.util.Map<String, Boolean> checkServiceHealth() {
                return java.util.Map.of("postgres", false, "spring-boot-app", false);
            }
            @Override public boolean waitForHealthy(java.time.Duration timeout) { return false; }
        };
        VaadinDockerTestRunner.FullTestResult result = runner.runAllTests();
        assertFalse(result.success());
        assertEquals("Services not healthy", result.message());
    }

    @Test
    void runAllTests_successPath() throws Exception {
        Files.createDirectories(tempDir.resolve("docker"));
        Files.writeString(tempDir.resolve("docker/docker-compose.test.yml"), "services: {}");
        ScriptedRunner runner = new ScriptedRunner(project()) {
            @Override protected Process startProcess(ProcessBuilder pb) {
                started++;
                List<String> cmd = pb.command();
                if (cmd.contains("run")) return new FakeProcess(0, "tests passed");
                return new FakeProcess(0, "ok");
            }
            @Override protected java.util.Map<String, Boolean> checkServiceHealth() {
                return java.util.Map.of("postgres", true, "spring-boot-app", true);
            }
        };
        VaadinDockerTestRunner.FullTestResult result = runner.runAllTests();
        assertTrue(result.success());
        assertEquals("All tests passed", result.message());
    }

    @Test
    void stopEnvironment_handlesNullAndDeadProcess() {
        ScriptedRunner runner = new ScriptedRunner(project());
        assertDoesNotThrow(runner::stopEnvironment);
    }
}
