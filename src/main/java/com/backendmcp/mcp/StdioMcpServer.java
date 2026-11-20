package com.backendmcp.mcp;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * Stdio JSON-RPC MCP server entry point.
 * <p>
 * Reads JSON-RPC requests from stdin and delegates processing to {@link McpRequestHandler}.
 * Writes responses to stdout so stdout carries ONLY JSON-RPC messages, as required by
 * the MCP stdio transport. Console logging is routed to stderr by {@link Main#silenceConsoleLogging()}.
 * <p>
 * This bypasses {@link org.springframework.ai.mcp.server.autoconfigure.McpServerAutoConfiguration}
 * entirely, because MCP SDK 0.18.2's stdio transport does not return responses for
 * {@code tools/list} and {@code tools/call} (confirmed via bytecode analysis and live
 * testing).
 */
@Component
@Order(1)
@ConditionalOnProperty(name = "mcp.stdio.enabled", havingValue = "true", matchIfMissing = true)
public class StdioMcpServer implements CommandLineRunner {

    private final McpRequestHandler handler;

    public StdioMcpServer(McpRequestHandler handler) {
        this.handler = handler;
    }

    @Override
    public void run(String... args) throws Exception {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                try {
                    String response = handler.handleRequest(trimmed);
                    if (response != null) {
                        System.out.println(response);
                        System.out.flush();
                    }
                } catch (Exception e) {
                    System.err.println("Error handling MCP request: " + e.getMessage());
                }
            }
        }
    }
}
