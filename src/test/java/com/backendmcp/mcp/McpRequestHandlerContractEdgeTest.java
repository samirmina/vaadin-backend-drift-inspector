package com.backendmcp.mcp;

import com.backendmcp.controller.DriftController;
import com.backendmcp.mcp.http.McpHttpController;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Deterministic negative/edge contract tests for shared MCP request handling,
 * including JSON-RPC envelopes, escaping, and drift endpoint edges. Exercises the
 * same handler path used by stdio and HTTP transports.
 */
class McpRequestHandlerContractEdgeTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private McpRequestHandler handler() {
        return new McpRequestHandler(List.of(), Map.of(), Map.of(), mapper);
    }

    private JsonNode parse(String json) throws Exception {
        return mapper.readTree(json);
    }

    @Test
    void malformedJsonReturnsParseErrorEnvelope() throws Exception {
        String resp = handler().handleRequest("{not-json");
        JsonNode n = parse(resp);
        assertEquals("2.0", n.path("jsonrpc").asText());
        assertTrue(n.get("id") == null || n.get("id").isNull(), "parse error id should be null/absent: " + resp);
        assertEquals(-32700, n.path("error").path("code").asInt(), resp);
        assertTrue(n.path("error").path("message").asText().contains("Parse error"), resp);
    }

    @Test
    void emptyOrBlankRequestReturnsParseError() throws Exception {
        for (String bad : new String[]{"", "   ", null}) {
            String resp = handler().handleRequest(bad);
            JsonNode n = parse(resp);
            assertEquals(-32700, n.path("error").path("code").asInt(), "bad=" + bad + " resp=" + resp);
            assertTrue(n.get("id") == null || n.get("id").isNull());
        }
    }

    @Test
    void nonObjectJsonReturnsInvalidRequest() throws Exception {
        String resp = handler().handleRequest("[1,2,3]");
        JsonNode n = parse(resp);
        assertEquals(-32600, n.path("error").path("code").asInt(), resp);
        assertTrue(n.get("id") == null || n.get("id").isNull(), resp);
    }

    @Test
    void missingMethodReturnsInvalidRequestPreservingId() throws Exception {
        String resp = handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":42,\"params\":{}}");
        JsonNode n = parse(resp);
        assertEquals(42, n.path("id").asInt());
        assertEquals(-32600, n.path("error").path("code").asInt(), resp);
        assertTrue(n.path("error").path("message").asText().contains("missing method"), resp);
    }

    @Test
    void nonStringMethodReturnsInvalidRequest() throws Exception {
        String resp = handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":\"x\",\"method\":123}");
        JsonNode n = parse(resp);
        assertEquals("x", n.path("id").asText());
        assertEquals(-32600, n.path("error").path("code").asInt(), resp);
    }

    @Test
    void unknownMethodReturnsMethodNotFound() throws Exception {
        String resp = handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"no/such/method\"}");
        JsonNode n = parse(resp);
        assertEquals(7, n.path("id").asInt());
        assertEquals(-32601, n.path("error").path("code").asInt(), resp);
        assertTrue(n.path("error").path("message").asText().contains("Method not found"), resp);
    }

    @Test
    void notificationReturnsNullAndHttpNoContent() throws Exception {
        String req = "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}";
        assertNull(handler().handleRequest(req), "stdio/handler path must return null for notification");

        McpHttpController http = new McpHttpController(handler());
        ResponseEntity<Object> r = http.handle(req, null);
        assertEquals(204, r.getStatusCode().value());
        assertNull(r.getBody());
    }

    @Test
    void toolsCallInvalidParamsAndUnknownToolReturnJsonRpcErrors() throws Exception {
        String missingName = handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{}}");
        JsonNode a = parse(missingName);
        assertEquals(-32602, a.path("error").path("code").asInt(), missingName);
        assertTrue(a.path("error").path("message").asText().contains("missing name"), missingName);

        String unknown = handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"__missing_tool__\",\"arguments\":{}}}");
        JsonNode b = parse(unknown);
        assertEquals(-32602, b.path("error").path("code").asInt(), unknown);
        assertTrue(b.path("error").path("message").asText().contains("Unknown tool"), unknown);
    }

    @Test
    void resourcesReadInvalidParamsAndUnknownUriReturnErrors() throws Exception {
        String missingUri = handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"resources/read\",\"params\":{}}");
        JsonNode a = parse(missingUri);
        assertEquals(-32602, a.path("error").path("code").asInt(), missingUri);
        assertTrue(a.path("error").path("message").asText().contains("missing uri"), missingUri);

        String unknown = handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"resources/read\",\"params\":{\"uri\":\"drift://no/such/resource\"}}");
        JsonNode b = parse(unknown);
        assertEquals(-32602, b.path("error").path("code").asInt(), unknown);
        assertTrue(b.path("error").path("message").asText().contains("Unknown resource URI"), unknown);
    }

    @Test
    void promptsGetInvalidParamsAndUnknownPromptReturnErrors() throws Exception {
        String missingName = handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"prompts/get\",\"params\":{}}");
        JsonNode a = parse(missingName);
        assertEquals(-32602, a.path("error").path("code").asInt(), missingName);

        String unknown = handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":6,\"method\":\"prompts/get\",\"params\":{\"name\":\"__no_prompt__\"}}");
        JsonNode b = parse(unknown);
        assertEquals(-32602, b.path("error").path("code").asInt(), unknown);
        assertTrue(b.path("error").path("message").asText().contains("Unknown prompt"), unknown);
    }

    @Test
    void initializeAndListsReturnWellFormedSuccessEnvelopes() throws Exception {
        JsonNode init = parse(handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":\"i\",\"method\":\"initialize\",\"params\":{}}"));
        assertEquals("i", init.path("id").asText());
        assertEquals("2024-11-05", init.path("result").path("protocolVersion").asText(), init.toString());
        assertTrue(init.path("result").path("capabilities").isObject());
        assertTrue(init.path("result").path("serverInfo").isObject());

        JsonNode tools = parse(handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}"));
        assertTrue(tools.path("result").path("tools").isArray(), tools.toString());

        JsonNode resources = parse(handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"resources/list\",\"params\":{}}"));
        assertTrue(resources.path("result").path("resources").isArray(), resources.toString());

        JsonNode prompts = parse(handler().handleRequest("{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"prompts/list\"}"));
        assertTrue(prompts.path("result").path("prompts").isArray(), prompts.toString());
    }

    @Test
    void driftControllerNullAndEdgeInputsReturnBadRequest() {
        DriftController c = new DriftController(handler(), mapper);
        ResponseEntity<Object> r1 = c.analyzeDrift(null);
        assertEquals(400, r1.getStatusCode().value());
        Map<String, String> blanks = new HashMap<>();
        blanks.put("backendRoot", " \t");
        blanks.put("vaadinRoot", "\n");
        ResponseEntity<Object> r2 = c.analyzeDrift(blanks);
        assertEquals(400, r2.getStatusCode().value());
        assertTrue(String.valueOf(((Map<?, ?>) r2.getBody()).get("error")).contains("backendRoot and vaadinRoot"));
    }

    @Test
    void driftControllerEscapesSpecialCharactersInJsonRpcEnvelope() throws Exception {
        DriftController c = new DriftController(handler(), mapper);
        Map<String, String> req = new HashMap<>();
        req.put("backendRoot", "C:\\tmp\\\"q\n\r\t\\end");
        req.put("vaadinRoot", "/v/\"path\"/ü");
        ResponseEntity<Object> resp = c.analyzeDrift(req);
        assertNotNull(resp.getBody());
        // Handler should receive valid JSON regardless of path characters (constructed via ObjectNode).
        if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() instanceof JsonNode node) {
            assertEquals("2.0", node.path("jsonrpc").asText());
            assertEquals("drift-1", node.path("id").asText());
            assertTrue(node.has("result") || node.has("error"));
        } else if (resp.getStatusCode().is5xxServerError()) {
            assertTrue(resp.getBody() instanceof Map);
        } else {
            fail("unexpected response: status=" + resp.getStatusCode() + " body=" + resp.getBody());
        }
    }

    @Test
    void stdioAndHttpProduceEquivalentJsonForSameRequest() throws Exception {
        String req = "{\"jsonrpc\":\"2.0\",\"id\":99,\"method\":\"unknown/method\",\"params\":{}}";
        String stdioBody = handler().handleRequest(req);
        ResponseEntity<Object> httpResp = new McpHttpController(handler()).handle(req, null);
        assertEquals(200, httpResp.getStatusCode().value());
        assertEquals(parse(stdioBody), parse(String.valueOf(httpResp.getBody())));
    }
}
