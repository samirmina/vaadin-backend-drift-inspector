package com.backendmcp;

import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import com.backendmcp.mcp.McpServerApplication;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;

/**
 * Entry point for the Vaadin Backend Drift Inspector MCP server.
 * <p>
 * Pure MCP stdio server - no CLI mode. Bootstraps Spring Boot with {@link McpServerApplication}
 * which wires the {@link com.backendmcp.mcp.StdioMcpServer} command-line runner to handle
 * the MCP stdio JSON-RPC protocol.
 * <p>
 * MCP clients connect via {@code java -jar vaadin-backend-drift-inspector-*.jar}.
 * The banner is disabled and logging is routed to stderr so that stdout carries
 * ONLY JSON-RPC messages, as required by the MCP stdio transport.
 */
public class Main {

    public static void main(String[] args) {
        silenceConsoleLogging();
        SpringApplication application = new SpringApplication(McpServerApplication.class);
        application.setBannerMode(Banner.Mode.OFF);
        application.run(args);
    }

    /**
     * Reconfigures the Logback root logger so that all console output is routed to
     * {@link System#err}. This must run before {@link SpringApplication} initializes so
     * that Spring Boot's own startup logging does not pollute stdout, which the MCP
     * stdio transport reserves exclusively for JSON-RPC messages.
     */
    private static void silenceConsoleLogging() {
        LoggerContext context = (LoggerContext) org.slf4j.LoggerFactory.getILoggerFactory();
        Logger root = context.getLogger(Logger.ROOT_LOGGER_NAME);
        root.setLevel(Level.OFF);
    }
}
