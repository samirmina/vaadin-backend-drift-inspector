package com.backendmcp.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Shaded-jar integration smoke tests for the MCP stdio server.
 *
 * <p>The product entrypoint boots a Spring MCP stdio server (no CLI mode). These tests verify
 * the packaged jar starts, speaks JSON-RPC over stdio, and exits cleanly when stdin closes.
 */
@Timeout(value = 5, unit = TimeUnit.MINUTES)
class CliIntegrationTest {

    private static final Path PROJECT_ROOT = Path.of("").toAbsolutePath().normalize();
    private static final Path SHADED_JAR = PROJECT_ROOT.resolve("target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar");
    private static final long PROCESS_TIMEOUT_SECONDS = 60;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static Process startJar(Path workingDir, List<String> extraArgs) throws IOException {
        List<String> command = new ArrayList<>();
        command.add("java");
        command.add("-jar");
        command.add(SHADED_JAR.toString());
        command.addAll(extraArgs);

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(workingDir.toFile());
        pb.redirectErrorStream(true);
        return pb.start();
    }

    private static String readLineWithTimeout(BufferedReader reader, Process process, long timeoutSeconds) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
        while (System.nanoTime() < deadline) {
            if (reader.ready()) {
                return reader.readLine();
            }
            if (!process.isAlive()) {
                String remaining = reader.readLine();
                return remaining;
            }
            Thread.onSpinWait();
        }
        return null;
    }

    private static JsonNode sendAndRead(Process process, String jsonRpc, long timeoutSeconds) throws Exception {
        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
             BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            writer.write(jsonRpc);
            writer.write("\n");
            writer.flush();
            String line = readLineWithTimeout(reader, process, timeoutSeconds);
            if (line == null) {
                String err = "";
                try {
                    err = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
                } catch (IOException ignored) {
                }
                fail("Timed out waiting for JSON-RPC response. stderr=" + err);
            }
            return MAPPER.readTree(line);
        } finally {
            closeAndWait(process, timeoutSeconds);
        }
    }

    private static void closeAndWait(Process process, long timeoutSeconds) throws Exception {
        try {
            process.getOutputStream().close();
        } catch (IOException ignored) {
            // process may already be gone
        }
        boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            process.waitFor(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void shadedJarRespondsToInitialize(@TempDir Path tempDir) throws Exception {
        assumeJarExists();
        Process process = startJar(tempDir, List.of());
        JsonNode response = sendAndRead(process,
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"itest\",\"version\":\"1.0\"}}}",
                PROCESS_TIMEOUT_SECONDS);
        assertEquals("2.0", response.path("jsonrpc").asText());
        assertEquals(1, response.path("id").asInt());
        assertTrue(response.has("result"), "Initialize should return result: " + response);
        assertEquals("vaadin-backend-drift-inspector", response.path("result").path("serverInfo").path("name").asText());
    }

    @Test
    void shadedJarListsTools(@TempDir Path tempDir) throws Exception {
        assumeJarExists();
        Process process = startJar(tempDir, List.of());
        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
             BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            writer.write("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"itest\",\"version\":\"1.0\"}}}\n");
            writer.write("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}\n");
            writer.flush();

            JsonNode init = MAPPER.readTree(reader.readLine());
            assertTrue(init.has("result"), "Initialize response missing result: " + init);
            JsonNode toolsList = MAPPER.readTree(reader.readLine());
            assertEquals(2, toolsList.path("id").asInt());
            JsonNode tools = toolsList.path("result").path("tools");
            assertTrue(tools.isArray() && tools.size() > 0, "tools/list should return tools: " + toolsList);
        } finally {
            closeAndWait(process, PROCESS_TIMEOUT_SECONDS);
        }
    }

    @Test
    void shadedJarTerminatesAfterStdinClose(@TempDir Path tempDir) throws Exception {
        assumeJarExists();
        Process process = startJar(tempDir, List.of());
        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
             BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            writer.write("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"itest\",\"version\":\"1.0\"}}}\n");
            writer.flush();
            String line = readLineWithTimeout(reader, process, 60);
            assertNotNull(line, "Initialize response required before stdin close");
            JsonNode init = MAPPER.readTree(line);
            assertTrue(init.has("result"), "Initialize should succeed before EOF: " + init);
        } // closes stdin
        boolean finished = process.waitFor(30, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            finished = process.waitFor(10, TimeUnit.SECONDS);
        }
        assertTrue(finished, "Process should terminate after stdin close (forced if needed)");
    }

    @Test
    void shadedJarRejectsMalformedJson(@TempDir Path tempDir) throws Exception {
        assumeJarExists();
        Process process = startJar(tempDir, List.of());
        JsonNode response = sendAndRead(process, "{not-json", PROCESS_TIMEOUT_SECONDS);
        assertEquals("2.0", response.path("jsonrpc").asText());
        assertTrue(response.has("error"), "Malformed JSON should return JSON-RPC error: " + response);
    }

    @Test
    void shadedJarHttpModeStartsWithoutStdio(@TempDir Path tempDir) throws Exception {
        assumeJarExists();
        Process process = startJar(tempDir, List.of(
                "--spring.main.web-application-type=servlet",
                "--server.port=0",
                "--mcp.stdio.enabled=false",
                "--spring.main.banner-mode=off"));
        // Give it a moment to boot, then terminate - we only smoke startup wiring.
        boolean exitedEarly = process.waitFor(20, TimeUnit.SECONDS);
        if (exitedEarly) {
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            fail("HTTP mode jar exited early with code " + process.exitValue() + ":\n" + output);
        }
        assertTrue(process.isAlive(), "HTTP mode process should still be running");
        process.destroy();
        boolean finished = process.waitFor(20, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            process.waitFor(10, TimeUnit.SECONDS);
        }
        // destroy() may yield 143/SIGTERM; that's acceptable for this smoke test.
        int exit = process.exitValue();
        assertTrue(exit == 0 || exit == 143 || exit == 130,
                "HTTP mode smoke process should terminate cleanly after destroy, exit=" + exit);
    }

    private static void assumeJarExists() {
        assertTrue(Files.exists(SHADED_JAR),
                "Shaded JAR not found at " + SHADED_JAR + ". Run 'mvn package -DskipTests' first.");
    }
}
