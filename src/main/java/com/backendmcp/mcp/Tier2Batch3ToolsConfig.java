package com.backendmcp.mcp;

import com.backendmcp.analysis.dbpool.DbPoolAnalyzer;
import com.backendmcp.analysis.dbpool.DbPoolAnalyzer.DbPoolAnalysisResult;
import com.backendmcp.analysis.cors.CorsAnalyzer;
import com.backendmcp.analysis.cors.CorsAnalyzer.CorsAnalysisResult;
import com.backendmcp.analysis.fileupload.FileUploadAnalyzer;
import com.backendmcp.analysis.fileupload.FileUploadAnalyzer.FileUploadAnalysisResult;
import com.backendmcp.analysis.session.SessionCsrfAnalyzer;
import com.backendmcp.analysis.session.SessionCsrfAnalyzer.SessionCsrfAnalysisResult;
import com.backendmcp.analysis.websocket.WebSocketAnalyzer;
import com.backendmcp.analysis.websocket.WebSocketAnalyzer.WebSocketAnalysisResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Tier 2 Batch 3 MCP tools: infrastructure and security analyzers.
 * <p>
 * Registers tools for:
 * <ul>
 *   <li>{@code analyze_db_pool} — HikariCP connection pool configuration</li>
 *   <li>{@code analyze_session_csrf} — Session timeout, CSRF, cookie attributes</li>
 *   <li>{@code analyze_cors} — CORS configuration, permissive origins</li>
 *   <li>{@code analyze_file_upload} — Multipart config, size limits, virus scanning</li>
 *   <li>{@code analyze_websocket} — WebSocket config, authentication, message size</li>
 * </ul>
 */
@Configuration
public class Tier2Batch3ToolsConfig {

    /* --------------------------------------------------------------- */
    /* Database Connection Pool                                        */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeDbPool() {
        return McpToolsConfig.tool("analyze_db_pool",
                "Analyze database connection pool: HikariCP config, max pool size, connection timeout, leak detection, validation query, idle timeout.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    DbPoolAnalyzer analyzer = new DbPoolAnalyzer();
                    DbPoolAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Session & CSRF                                                  */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeSessionCsrf() {
        return McpToolsConfig.tool("analyze_session_csrf",
                "Analyze session and CSRF security: CSRF protection, CSRF disabled, session timeout, SameSite/Secure/HttpOnly cookie attributes.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    SessionCsrfAnalyzer analyzer = new SessionCsrfAnalyzer();
                    SessionCsrfAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* CORS                                                            */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeCors() {
        return McpToolsConfig.tool("analyze_cors",
                "Analyze CORS configuration: missing CORS config, permissive origins (*), allowed methods/headers, Spring MVC CORS config.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    CorsAnalyzer analyzer = new CorsAnalyzer();
                    CorsAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* File Upload                                                     */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeFileUpload() {
        return McpToolsConfig.tool("analyze_file_upload",
                "Analyze file upload: multipart config, max file/request size, temp location, file size/type validation, virus scanning.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    FileUploadAnalyzer analyzer = new FileUploadAnalyzer();
                    FileUploadAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* WebSocket                                                       */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeWebSocket() {
        return McpToolsConfig.tool("analyze_websocket",
                "Analyze WebSocket: missing config, endpoints without authentication, message size limits, connect timeout, allowed origins, error handler.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    WebSocketAnalyzer analyzer = new WebSocketAnalyzer();
                    WebSocketAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }
}
