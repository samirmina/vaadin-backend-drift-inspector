package com.backendmcp;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import com.backendmcp.mcp.McpServerApplication;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;

import java.util.Arrays;

/**
 * Entry point for the Vaadin Backend Drift Inspector MCP server.
 * <p>
 * Pure MCP stdio server - no CLI mode. Bootstraps Spring Boot with {@link McpServerApplication}
 * which wires the {@link com.backendmcp.mcp.StdioMcpServer} command-line runner to handle
 * the MCP stdio JSON-RPC protocol.
 * <p>
 * MCP clients connect via {@code java -jar vaadin-backend-drift-inspector-*.jar}.
 * In default stdio mode the banner is disabled and console logging is routed to stderr so that
 * stdout carries ONLY JSON-RPC messages. In servlet/HTTP mode (or when stdio runner is disabled)
 * logging remains enabled for diagnostics.
 */
public class Main {

    public static void main(String[] args) {
        if (shouldSilenceConsoleLogging(args)) {
            silenceConsoleLogging();
        }
        SpringApplication application = new SpringApplication(McpServerApplication.class);
        application.setBannerMode(Banner.Mode.OFF);
        application.setWebApplicationType(resolveWebApplicationType(args));
        application.run(args);
    }

    static WebApplicationType resolveWebApplicationType(String[] args) {
        String explicit = propertyValue(args, "spring.main.web-application-type");
        if (explicit != null && !explicit.isBlank()) {
            String normalized = explicit.trim().toLowerCase();
            if ("servlet".equals(normalized)) {
                return WebApplicationType.SERVLET;
            }
            if ("reactive".equals(normalized)) {
                return WebApplicationType.REACTIVE;
            }
            if ("none".equals(normalized)) {
                return WebApplicationType.NONE;
            }
        }
        String transport = propertyValue(args, "mcp.transport");
        if (transport != null) {
            String t = transport.trim().toLowerCase();
            if ("http".equals(t) || "both".equals(t)) {
                return WebApplicationType.SERVLET;
            }
            if ("stdio".equals(t) || "none".equals(t)) {
                return WebApplicationType.NONE;
            }
        }
        return WebApplicationType.NONE;
    }

    static boolean shouldSilenceConsoleLogging(String[] args) {
        // Explicit stdio disable (HTTP/test/servlet contract runs) -> keep diagnostics.
        if (isFalseProperty(args, "mcp.stdio.enabled")) {
            return false;
        }
        // Servlet/web modes keep logging; stdio MCP must keep stdout protocol-only.
        String webType = propertyValue(args, "spring.main.web-application-type");
        if (webType != null && !"none".equalsIgnoreCase(webType.trim())) {
            return false;
        }
        return true;
    }

    private static boolean isFalseProperty(String[] args, String key) {
        String value = propertyValue(args, key);
        return value != null && "false".equalsIgnoreCase(value.trim());
    }

    private static String propertyValue(String[] args, String key) {
        if (args != null) {
            for (String arg : args) {
                if (arg == null) {
                    continue;
                }
                String prefix = "--" + key + "=";
                if (arg.startsWith(prefix)) {
                    return arg.substring(prefix.length());
                }
            }
        }
        String sys = System.getProperty(key);
        if (sys != null) {
            return sys;
        }
        return firstSpringApplicationJsonValue(key);
    }

    private static String firstSpringApplicationJsonValue(String key) {
        String json = System.getenv("SPRING_APPLICATION_JSON");
        if (json == null || json.isBlank()) {
            json = System.getProperty("SPRING_APPLICATION_JSON");
        }
        if (json == null || json.isBlank()) {
            json = System.getProperty("spring.application.json");
        }
        if (json == null || json.isBlank()) {
            return null;
        }
        // Minimal extraction without adding JSON deps in Main bootstrap path.
        // Handles values like "mcp.stdio.enabled":false and "spring.main.web-application-type":"servlet"
        String needle = "\"" + key + "\"";
        int i = json.indexOf(needle);
        if (i < 0) {
            return null;
        }
        int colon = json.indexOf(':', i + needle.length());
        if (colon < 0) {
            return null;
        }
        int j = colon + 1;
        while (j < json.length() && Character.isWhitespace(json.charAt(j))) {
            j++;
        }
        if (j >= json.length()) {
            return null;
        }
        char c = json.charAt(j);
        if (c == '"') {
            int end = json.indexOf('"', j + 1);
            return end > j ? json.substring(j + 1, end) : null;
        }
        int end = j;
        while (end < json.length()) {
            char ch = json.charAt(end);
            if (ch == ',' || ch == '}' || Character.isWhitespace(ch)) {
                break;
            }
            end++;
        }
        return end > j ? json.substring(j, end) : null;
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
