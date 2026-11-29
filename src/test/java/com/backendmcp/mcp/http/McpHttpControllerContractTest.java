package com.backendmcp.mcp.http;

import com.backendmcp.mcp.McpRequestHandler;
import com.backendmcp.mcp.McpToolsConfig;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class McpHttpControllerContractTest {

    private MockMvc mvc() {
        ToolCallback ok = McpToolsConfig.tool("ok", "desc", "{}", args -> "{\"ok\":true}");
        McpRequestHandler handler = new McpRequestHandler(List.of(ok), Map.of(), Map.of());
        return MockMvcBuilders.standaloneSetup(new McpHttpController(handler)).build();
    }

    @Test
    void postToolsListReturnsJsonRpc() throws Exception {
        mvc().perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.result.tools[0].name").value("ok"));
    }

    @Test
    void emptyBodyReturnsParseError() throws Exception {
        mvc().perform(post("/mcp").contentType(MediaType.APPLICATION_JSON).content(""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value(-32700));
    }
}
