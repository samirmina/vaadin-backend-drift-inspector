package com.backendmcp.tracing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TracingRunnerTest {

    @Test
    void testRunnerConstruction() {
        TracingRunner runner = new TracingRunner(
                java.nio.file.Path.of("/tmp/project"),
                java.nio.file.Path.of("/tmp/agent.jar")
        );
        assertNotNull(runner);
    }

    @Test
    void testRunnerConstructionWithFullParams() {
        TracingRunner runner = new TracingRunner(
                java.nio.file.Path.of("/tmp/project"),
                java.nio.file.Path.of("/tmp/agent.jar"),
                java.nio.file.Path.of("/tmp/output.jsonl"),
                java.util.List.of("-Xmx512m"),
                java.util.Map.of("KEY", "value"),
                java.time.Duration.ofMinutes(5)
        );
        assertNotNull(runner);
    }
}
