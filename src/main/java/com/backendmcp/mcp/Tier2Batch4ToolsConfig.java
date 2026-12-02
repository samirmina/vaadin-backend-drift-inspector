package com.backendmcp.mcp;

import com.backendmcp.analysis.auditing.AuditingSoftDeleteAnalyzer;
import com.backendmcp.analysis.auditing.AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult;
import com.backendmcp.analysis.messaging.MessagingAnalyzer;
import com.backendmcp.analysis.messaging.MessagingAnalyzer.MessagingAnalysisResult;
import com.backendmcp.analysis.pagination.PaginationSortingAnalyzer;
import com.backendmcp.analysis.pagination.PaginationSortingAnalyzer.PaginationSortingAnalysisResult;
import com.backendmcp.analysis.retry.RetryTimeoutAnalyzer;
import com.backendmcp.analysis.retry.RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult;
import com.backendmcp.analysis.scheduled.ScheduledTasksAnalyzer;
import com.backendmcp.analysis.scheduled.ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Tier 2 Batch 4 MCP tools: messaging, scheduling, retry, pagination, auditing analyzers.
 * <p>
 * Registers tools for:
 * <ul>
 *   <li>{@code analyze_messaging} — JMS/Rabbit/Kafka listeners, DLQ, error handlers</li>
 *   <li>{@code analyze_scheduled_tasks} — @Scheduled, @EnableScheduling, error handling</li>
 *   <li>{@code analyze_retry_timeout} — @Retryable, @Timeout, backoff, circuit breaker</li>
 *   <li>{@code analyze_pagination_sorting} — Pageable, page size, sort support</li>
 *   <li>{@code analyze_auditing_soft_delete} — @EnableJpaAuditing, @SQLDelete, auditor</li>
 * </ul>
 */
@Configuration
public class Tier2Batch4ToolsConfig {

    /* --------------------------------------------------------------- */
    /* Messaging                                                       */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeMessaging() {
        return McpToolsConfig.tool("analyze_messaging",
                "Analyze messaging (JMS/RabbitMQ/Kafka): listeners, DLQ configuration, error handlers, acknowledgment mode, concurrency, retry.",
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
                    MessagingAnalyzer analyzer = new MessagingAnalyzer();
                    MessagingAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Scheduled Tasks                                                 */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeScheduledTasks() {
        return McpToolsConfig.tool("analyze_scheduled_tasks",
                "Analyze scheduled tasks: @EnableScheduling, @Scheduled methods, error handling, @Async, fixed rate vs fixed delay.",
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
                    ScheduledTasksAnalyzer analyzer = new ScheduledTasksAnalyzer();
                    ScheduledTasksAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Retry/Timeout                                                   */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeRetryTimeout() {
        return McpToolsConfig.tool("analyze_retry_timeout",
                "Analyze retry and timeout: @Retryable, @Timeout, backoff, max attempts, circuit breaker, RestTemplate/WebClient timeout settings.",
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
                    RetryTimeoutAnalyzer analyzer = new RetryTimeoutAnalyzer();
                    RetryTimeoutAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Pagination & Sorting                                            */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzePaginationSorting() {
        return McpToolsConfig.tool("analyze_pagination_sorting",
                "Analyze pagination and sorting: Pageable usage, max/default page size, default sort, controller pagination support.",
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
                    PaginationSortingAnalyzer analyzer = new PaginationSortingAnalyzer();
                    PaginationSortingAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Auditing & Soft Delete                                          */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeAuditingSoftDelete() {
        return McpToolsConfig.tool("analyze_auditing_soft_delete",
                "Analyze auditing and soft delete: @EnableJpaAuditing, @CreatedDate/@LastModifiedDate, @CreatedBy/@LastModifiedBy, @SQLDelete/@Where, AuditorAware.",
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
                    AuditingSoftDeleteAnalyzer analyzer = new AuditingSoftDeleteAnalyzer();
                    AuditingSoftDeleteAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }
}
