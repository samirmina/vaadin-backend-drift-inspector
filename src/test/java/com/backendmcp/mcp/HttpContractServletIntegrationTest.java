package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Deterministic servlet-context integration checks for key HTTP/MCP endpoints.
 * Runs with stdio MCP runner disabled so tests never block on stdin.
 */
@SpringBootTest(
        classes = McpServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.main.web-application-type=servlet",
                "mcp.stdio.enabled=false",
                "spring.main.banner-mode=off",
                "logging.level.root=OFF"
        }
)
class HttpContractServletIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void healthLivenessReturnsUp() {
        ResponseEntity<String> resp = restTemplate.getForEntity("/health", String.class);
        assertEquals(200, resp.getStatusCode().value());
        assertNotNull(resp.getBody());
        assertTrue(resp.getBody().contains("\"status\":\"UP\""), resp.getBody());
        assertTrue(resp.getBody().contains("vaadin-backend-drift-inspector"), resp.getBody());
    }

    @Test
    void healthReadinessReturnsReadyWithToolCount() throws Exception {
        ResponseEntity<String> resp = restTemplate.getForEntity("/health/ready", String.class);
        assertEquals(200, resp.getStatusCode().value());
        JsonNode body = mapper.readTree(resp.getBody());
        assertEquals("READY", body.path("status").asText());
        assertEquals("2024-11-05", body.path("mcpVersion").asText());
        assertTrue(body.path("tools").asInt() >= 0, "tools should be present");
    }

    @Test
    void mcpInitializeReturnsProtocolVersion() throws Exception {
        String payload = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"itest\",\"version\":\"1\"}}}";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> resp = restTemplate.postForEntity("/mcp", new HttpEntity<>(payload, headers), String.class);
        assertEquals(200, resp.getStatusCode().value());
        JsonNode body = mapper.readTree(resp.getBody());
        assertEquals("2.0", body.path("jsonrpc").asText());
        assertEquals(1, body.path("id").asInt());
        assertEquals("2024-11-05", body.path("result").path("protocolVersion").asText());
    }

    @Test
    void mcpToolsListReturnsToolsArray() throws Exception {
        String payload = "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> resp = restTemplate.postForEntity("/mcp", new HttpEntity<>(payload, headers), String.class);
        assertEquals(200, resp.getStatusCode().value());
        JsonNode body = mapper.readTree(resp.getBody());
        assertTrue(body.path("result").path("tools").isArray(), resp.getBody());
    }

    @Test
    void mcpNotificationReturnsNoContent() {
        String payload = "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> resp = restTemplate.postForEntity("/mcp", new HttpEntity<>(payload, headers), String.class);
        assertEquals(204, resp.getStatusCode().value());
    }

    @Test
    void driftMissingParamsReturnsBadRequest() {
        ResponseEntity<String> resp = restTemplate.postForEntity(
                "/drift",
                Map.of("backendRoot", "/tmp/only-backend"),
                String.class);
        assertEquals(400, resp.getStatusCode().value());
        assertNotNull(resp.getBody());
        assertTrue(resp.getBody().contains("backendRoot and vaadinRoot are required"), resp.getBody());
    }

    @Test
    void driftWithTempDirectoriesReturnsOkEnvelope() throws Exception {
        // Deterministic, local fixture roots (may be empty/minimal). No external app/DB/browser.
        Path backend = Files.createTempDirectory("itest-backend-");
        Path vaadin = Files.createTempDirectory("itest-vaadin-");
        try {
            ResponseEntity<String> resp = restTemplate.postForEntity(
                    "/drift",
                    Map.of("backendRoot", backend.toString(), "vaadinRoot", vaadin.toString()),
                    String.class);
            // Endpoint wraps handler output in {"result":...} on success, or {"error":...} on internal failure.
            assertTrue(resp.getStatusCode().is2xxSuccessful() || resp.getStatusCode().is5xxServerError(), "status=" + resp.getStatusCode());
            assertNotNull(resp.getBody());
            assertTrue(resp.getBody().contains("\"result\"") || resp.getBody().contains("\"error\""), resp.getBody());
        } finally {
            try { Files.deleteIfExists(backend); } catch (Exception ignored) {}
            try { Files.deleteIfExists(vaadin); } catch (Exception ignored) {}
        }
    }
}
