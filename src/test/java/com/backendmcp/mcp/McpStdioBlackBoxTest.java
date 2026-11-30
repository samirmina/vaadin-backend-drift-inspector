package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class McpStdioBlackBoxTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private Path jarPath() {
        Path p = Path.of("target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar").toAbsolutePath();
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.exists(p), "Packaged jar required for stdio black-box smoke: " + p);
        return p;
    }

    private List<JsonNode> send(List<String> requests) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("java", "-jar", jarPath().toString());
        pb.redirectErrorStream(false);
        Process proc = pb.start();
        try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(proc.getOutputStream(), StandardCharsets.UTF_8))) {
            for (String r : requests) { w.write(r); w.write("\n"); w.flush(); }
        }
        boolean exited = proc.waitFor(60, TimeUnit.SECONDS);
        if (!exited) { proc.destroyForcibly(); fail("stdio server did not exit on EOF"); }
        String stdout = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String stderr = new String(proc.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, proc.exitValue(), "stderr:\n" + stderr + "\nstdout:\n" + stdout);
        // stdout must contain only JSON-RPC lines (protocol)
        List<JsonNode> out = new ArrayList<>();
        for (String line : stdout.split("\\R")) {
            if (line.isBlank()) continue;
            out.add(MAPPER.readTree(line));
        }
        assertFalse(stderr.contains("{\"jsonrpc\""), "Protocol JSON leaked to stderr: " + stderr);
        return out;
    }

    @Test @Timeout(90)
    void initializeToolsListAndUnknownMethod() throws Exception {
        List<JsonNode> out = send(List.of(
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"blackbox\",\"version\":\"1\"}}}",
                "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}",
                "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}",
                "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"nope/method\",\"params\":{}}"
        ));
        assertEquals(3, out.size(), "notification should produce no response: " + out);
        JsonNode init = out.get(0);
        assertEquals(1, init.path("id").asInt());
        assertEquals("2024-11-05", init.path("result").path("protocolVersion").asText());
        JsonNode tools = out.get(1).path("result").path("tools");
        assertTrue(tools.isArray());
        assertEquals(81, tools.size(), "Default overlap-off tool count should be 81");
        boolean hasOverlap = false;
        for (JsonNode t : tools) if ("security_scan".equals(t.path("name").asText())) hasOverlap = true;
        assertFalse(hasOverlap, "overlap tool security_scan must be absent by default");
        JsonNode err = out.get(2);
        assertEquals(3, err.path("id").asInt());
        assertEquals(-32601, err.path("error").path("code").asInt());
    }

    @Test @Timeout(90)
    void malformedJsonReturnsParseError() throws Exception {
        List<JsonNode> out = send(List.of("{not-json", "{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"tools/list\",\"params\":{}}"));
        assertTrue(out.size() >= 1);
        assertEquals(-32700, out.get(0).path("error").path("code").asInt());
    }

    @Test @Timeout(90)
    void nonObjectParamsReturnsInvalidParams() throws Exception {
        List<JsonNode> out = send(List.of(
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"b\",\"version\":\"1\"}}}",
                "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":[]}"
        ));
        JsonNode err = out.stream().filter(n -> n.path("id").asInt() == 2).findFirst().orElseThrow();
        assertEquals(-32602, err.path("error").path("code").asInt());
    }

    @Test @Timeout(120)
    void overlapToolsEnabledWhenPropertySet() throws Exception {
        ProcessBuilder pb = new ProcessBuilder("java", "-Dmcp.tools.overlap.enabled=true", "-jar", jarPath().toString());
        pb.redirectErrorStream(false);
        Process proc = pb.start();
        try (BufferedWriter w = new BufferedWriter(new OutputStreamWriter(proc.getOutputStream(), StandardCharsets.UTF_8))) {
            w.write("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"blackbox\",\"version\":\"1\"}}}\n");
            w.write("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}\n");
            w.write("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}\n");
            w.flush();
        }
        boolean exited = proc.waitFor(90, TimeUnit.SECONDS);
        if (!exited) { proc.destroyForcibly(); fail("stdio server did not exit on EOF"); }
        String stdout = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String stderr = new String(proc.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, proc.exitValue(), "stderr:\n" + stderr + "\nstdout:\n" + stdout);
        List<JsonNode> out = new ArrayList<>();
        for (String line : stdout.split("\\R")) { if (!line.isBlank()) out.add(MAPPER.readTree(line)); }
        JsonNode tools = out.stream().filter(n -> n.path("id").asInt()==2).findFirst().orElseThrow().path("result").path("tools");
        assertEquals(94, tools.size(), "Opt-in overlap should expose 94 tools");
        boolean hasOverlap = false;
        for (JsonNode t : tools) if ("security_scan".equals(t.path("name").asText())) hasOverlap = true;
        assertTrue(hasOverlap, "overlap tool security_scan must be present when enabled");
    }
}
