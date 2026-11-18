package com.backendmcp.docker;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VaadinDockerTestRunnerTest {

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
    }
}
