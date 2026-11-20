package com.backendmcp.mcp;

import org.springframework.ai.mcp.server.autoconfigure.McpServerAutoConfiguration;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the Vaadin Backend Drift Inspector MCP server.
 * <p>
 * Bootstraps Spring Boot with a manually wired {@link StdioMcpServer} command-line
 * runner that handles the MCP stdio JSON-RPC protocol directly. {@link
 * McpServerAutoConfiguration} is excluded because MCP SDK 0.18.2's stdio transport
 * does not return responses for {@code tools/list} and {@code tools/call}.
 * <p>
 * MCP clients (e.g. Claude Desktop) connect via {@code java -jar vaadin-backend-drift-inspector-*.jar}.
 * The banner is disabled and logging is routed to stderr so that stdout carries
 * ONLY JSON-RPC messages, as required by the MCP stdio transport.
 * <p>
 * JPA entities, repositories, and DTOs are defined in {@code com.backendmcp.model},
 * {@code com.backendmcp.repository}, and {@code com.backendmcp.dto} for future
 * persistence needs; they are not activated at runtime since this server runs
 * exclusively over stdio transport.
 */
@SpringBootApplication(
        scanBasePackages = "com.backendmcp",
        exclude = {McpServerAutoConfiguration.class}
)
public class McpServerApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(McpServerApplication.class);
        application.setBannerMode(Banner.Mode.OFF);
        application.run(args);
    }
}
