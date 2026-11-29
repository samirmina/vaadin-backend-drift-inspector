package com.backendmcp.tracing;

import com.backendmcp.platform.BuildResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TracingRunnerExecutionTest {
    @TempDir Path tempDir;

    private Path fakeJava(String script) throws Exception {
        Path bin = tempDir.resolve("bin-" + System.nanoTime());
        Files.createDirectories(bin);
        Path fakeJava = bin.resolve("java");
        Files.writeString(fakeJava, script);
        assertTrue(fakeJava.toFile().setExecutable(true));
        return bin;
    }

    private String pathWith(Path bin) {
        return bin.toString() + File.pathSeparator + System.getenv().getOrDefault("PATH", "");
    }

    @Test
    void runWithTracingAndJarSuccessCapturesOutput() throws Exception {
        Path agent = tempDir.resolve("agent.jar");
        Files.writeString(agent, "x");
        Path fat = tempDir.resolve("app.jar");
        Files.writeString(fat, "x");
        Path bin = fakeJava("#!/bin/sh\necho OUT\n>&2 echo ERR\nexit 0\n");
        TracingRunner runner = new TracingRunner.Builder()
                .targetProjectRoot(tempDir)
                .agentJar(agent)
                .env(Map.of("PATH", pathWith(bin)))
                .timeout(Duration.ofSeconds(10))
                .jvmArgs(List.of("-Dk=v"))
                .outputFile(tempDir.resolve("trace.jsonl"))
                .build();
        BuildResult result = runner.runWithTracingAndJar(fat);
        assertTrue(result.success(), result.stderr());
        assertTrue(result.stdout().contains("OUT"));
        assertTrue(result.stderr().contains("ERR"));
        assertTrue(result.duration().toMillis() >= 0);
    }

    @Test
    void runWithTracingAndJarFailureReturnsStderr() throws Exception {
        Path agent = tempDir.resolve("agent.jar");
        Files.writeString(agent, "x");
        Path fat = tempDir.resolve("app.jar");
        Files.writeString(fat, "x");
        Path bin = fakeJava("#!/bin/sh\n>&2 echo BAD\nexit 2\n");
        TracingRunner runner = new TracingRunner.Builder()
                .targetProjectRoot(tempDir)
                .agentJar(agent)
                .env(Map.of("PATH", pathWith(bin)))
                .timeout(Duration.ofSeconds(10))
                .build();
        BuildResult result = runner.runWithTracingAndJar(fat);
        assertFalse(result.success());
        assertTrue(result.stderr().contains("BAD"));
    }

    @Test
    void runWithTracingAndJarTimeout() throws Exception {
        Path agent = tempDir.resolve("agent.jar");
        Files.writeString(agent, "x");
        Path fat = tempDir.resolve("app.jar");
        Files.writeString(fat, "x");
        Path bin = fakeJava("#!/bin/sh\nsleep 5\nexit 0\n");
        TracingRunner runner = new TracingRunner.Builder()
                .targetProjectRoot(tempDir)
                .agentJar(agent)
                .env(Map.of("PATH", pathWith(bin)))
                .timeout(Duration.ofMillis(100))
                .build();
        BuildResult result = runner.runWithTracingAndJar(fat);
        assertFalse(result.success());
        assertTrue(result.stderr().contains("timeout") || result.stderr().contains("Execution timeout"));
    }

    @Test
    void builderRequiresFields() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> new TracingRunner.Builder().build());
        assertTrue(ex.getMessage().contains("required"));
    }
}
