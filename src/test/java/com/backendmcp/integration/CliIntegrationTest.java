package com.backendmcp.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CliIntegrationTest {

    private static final Path TEST_DATA_BACKEND = Path.of("test-data/backend");
    private static final Path TEST_DATA_VAADIN = Path.of("test-data/vaadin");
    private static final Path SHADED_JAR = Path.of("target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar");

    @Test
    void testCliDriftDetectionJsonOutput(@TempDir Path tempDir) throws Exception {
        assumeJarExists();

        Path outputFile = tempDir.resolve("drift-report.json");
        
        ProcessBuilder pb = new ProcessBuilder(
            "java", "-jar", SHADED_JAR.toString(),
            TEST_DATA_BACKEND.toString(),
            TEST_DATA_VAADIN.toString(),
            "-o", "json"
        );
        pb.directory(new File("."));
        pb.redirectErrorStream(true);
        
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes());
        int exitCode = process.waitFor();
        
        assertEquals(0, exitCode, "CLI should exit successfully: " + output);
        
        // Parse JSON output
        assertTrue(output.contains("orphanedVaadinBindings"), "Output should contain orphanedVaadinBindings");
        assertTrue(output.contains("missingUiForBackendFeatures"), "Output should contain missingUiForBackendFeatures");
        assertTrue(output.contains("structuralIssues"), "Output should contain structuralIssues");
    }

    @Test
    void testCliDriftDetectionTextOutput(@TempDir Path tempDir) throws Exception {
        assumeJarExists();

        ProcessBuilder pb = new ProcessBuilder(
            "java", "-jar", SHADED_JAR.toString(),
            TEST_DATA_BACKEND.toString(),
            TEST_DATA_VAADIN.toString(),
            "-o", "text"
        );
        pb.directory(new File("."));
        pb.redirectErrorStream(true);
        
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes());
        int exitCode = process.waitFor();
        
        assertEquals(0, exitCode, "CLI should exit successfully: " + output);
        assertTrue(output.contains("Drift Report"), "Text output should contain Drift Report header");
        assertTrue(output.contains("Orphaned Vaadin Bindings"), "Text output should contain Orphaned Vaadin Bindings");
    }

    @Test
    void testCliWithConfigFile(@TempDir Path tempDir) throws Exception {
        assumeJarExists();

        String configYaml = """
            exclude:
              fields:
                - "name"
            """;
        Path configFile = tempDir.resolve("drift-inspector.yaml");
        Files.writeString(configFile, configYaml);

        ProcessBuilder pb = new ProcessBuilder(
            "java", "-jar", SHADED_JAR.toString(),
            TEST_DATA_BACKEND.toString(),
            TEST_DATA_VAADIN.toString(),
            "-c", configFile.toString(),
            "-o", "json"
        );
        pb.directory(new File("."));
        pb.redirectErrorStream(true);
        
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes());
        int exitCode = process.waitFor();
        
        assertEquals(0, exitCode, "CLI should exit successfully with config: " + output);
        assertTrue(output.contains("orphanedVaadinBindings"));
    }

    @Test
    void testCliInvalidConfigFailsFast(@TempDir Path tempDir) throws Exception {
        assumeJarExists();

        String configYaml = """
            severity:
              ENTITY_FIELD: "INVALID"
            """;
        Path configFile = tempDir.resolve("drift-inspector.yaml");
        Files.writeString(configFile, configYaml);

        ProcessBuilder pb = new ProcessBuilder(
            "java", "-jar", SHADED_JAR.toString(),
            TEST_DATA_BACKEND.toString(),
            TEST_DATA_VAADIN.toString(),
            "-c", configFile.toString()
        );
        pb.directory(new File("."));
        pb.redirectErrorStream(true);
        
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes());
        int exitCode = process.waitFor();
        
        assertNotEquals(0, exitCode, "CLI should fail with invalid config");
        assertTrue(output.contains("Config validation failed"), "Should show validation error: " + output);
        assertTrue(output.contains("ENTITY_FIELD"), "Should mention invalid field");
    }

    @Test
    void testCliCapabilityMap(@TempDir Path tempDir) throws Exception {
        assumeJarExists();

        ProcessBuilder pb = new ProcessBuilder(
            "java", "-jar", SHADED_JAR.toString(),
            TEST_DATA_BACKEND.toString(),
            TEST_DATA_VAADIN.toString(),
            "--capability-map"
        );
        pb.directory(new File("."));
        pb.redirectErrorStream(true);
        
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes());
        int exitCode = process.waitFor();
        
        assertEquals(0, exitCode, "CLI should exit successfully with capability map: " + output);
        assertTrue(output.contains("C4"), "Should contain C4 diagram");
    }

    @Test
    void testCliSecurityScan(@TempDir Path tempDir) throws Exception {
        assumeJarExists();

        ProcessBuilder pb = new ProcessBuilder(
            "java", "-jar", SHADED_JAR.toString(),
            TEST_DATA_BACKEND.toString(),
            TEST_DATA_VAADIN.toString(),
            "--security-scan"
        );
        pb.directory(new File("."));
        pb.redirectErrorStream(true);
        
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes());
        int exitCode = process.waitFor();
        
        assertEquals(0, exitCode, "CLI should exit successfully with security scan: " + output);
        assertTrue(output.contains("Total findings"), "Should show security findings summary");
    }

    @Test
    void testCliNavigationAnalysis(@TempDir Path tempDir) throws Exception {
        assumeJarExists();

        ProcessBuilder pb = new ProcessBuilder(
            "java", "-jar", SHADED_JAR.toString(),
            TEST_DATA_BACKEND.toString(),
            TEST_DATA_VAADIN.toString(),
            "--navigation"
        );
        pb.directory(new File("."));
        pb.redirectErrorStream(true);
        
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes());
        int exitCode = process.waitFor();
        
        assertEquals(0, exitCode, "CLI should exit successfully with navigation: " + output);
        assertTrue(output.contains("Total pages"), "Should show navigation summary");
    }

    @Test
    void testCliIncrementalMode(@TempDir Path tempDir) throws Exception {
        assumeJarExists();

        Path cacheDir = tempDir.resolve(".drift-cache");
        
        // First run
        ProcessBuilder pb1 = new ProcessBuilder(
            "java", "-jar", SHADED_JAR.toString(),
            TEST_DATA_BACKEND.toString(),
            TEST_DATA_VAADIN.toString(),
            "--incremental",
            "--cache-dir", cacheDir.toString()
        );
        pb1.directory(new File("."));
        pb1.redirectErrorStream(true);
        
        Process process1 = pb1.start();
        String output1 = new String(process1.getInputStream().readAllBytes());
        int exitCode1 = process1.waitFor();
        assertEquals(0, exitCode1, "First incremental run should succeed: " + output1);
        
        // Second run (should use cache)
        ProcessBuilder pb2 = new ProcessBuilder(
            "java", "-jar", SHADED_JAR.toString(),
            TEST_DATA_BACKEND.toString(),
            TEST_DATA_VAADIN.toString(),
            "--incremental",
            "--cache-dir", cacheDir.toString()
        );
        pb2.directory(new File("."));
        pb2.redirectErrorStream(true);
        
        Process process2 = pb2.start();
        String output2 = new String(process2.getInputStream().readAllBytes());
        int exitCode2 = process2.waitFor();
        assertEquals(0, exitCode2, "Second incremental run should succeed: " + output2);
        
        // Cache should exist
        assertTrue(Files.exists(cacheDir), "Cache directory should exist");
    }

    @Test
    void testCliHelpOutput() throws Exception {
        assumeJarExists();

        ProcessBuilder pb = new ProcessBuilder(
            "java", "-jar", SHADED_JAR.toString(),
            "--help"
        );
        pb.directory(new File("."));
        pb.redirectErrorStream(true);
        
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes());
        int exitCode = process.waitFor();
        
        assertEquals(0, exitCode, "Help should exit successfully");
        assertTrue(output.contains("drift-inspector"), "Help should show command name");
        assertTrue(output.contains("--incremental"), "Help should show incremental flag");
        assertTrue(output.contains("--capability-map"), "Help should show capability-map flag");
        assertTrue(output.contains("--security-scan"), "Help should show security-scan flag");
        assertTrue(output.contains("--navigation"), "Help should show navigation flag");
    }

    private void assumeJarExists() {
        if (!Files.exists(SHADED_JAR)) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, "Shaded JAR not found at " + SHADED_JAR + ". Run 'mvn package -DskipTests' first.");
        }
    }
}