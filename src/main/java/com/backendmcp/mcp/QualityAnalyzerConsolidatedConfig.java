package com.backendmcp.mcp;

import com.backendmcp.platform.TargetProject;
import com.backendmcp.analysis.auditing.AuditingSoftDeleteAnalyzer;
import com.backendmcp.analysis.auditing.AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult;
import com.backendmcp.analysis.actuator.ActuatorExposureAnalyzer;
import com.backendmcp.analysis.actuator.ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult;
import com.backendmcp.analysis.backward.BackwardCompatibilityAnalyzer;
import com.backendmcp.analysis.backward.BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult;
import com.backendmcp.analysis.config.ConfigPropertiesAnalyzer;
import com.backendmcp.analysis.config.ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult;
import com.backendmcp.analysis.cors.CorsAnalyzer;
import com.backendmcp.analysis.cors.CorsAnalyzer.CorsAnalysisResult;
import com.backendmcp.analysis.dbpool.DbPoolAnalyzer;
import com.backendmcp.analysis.dbpool.DbPoolAnalyzer.DbPoolAnalysisResult;
import com.backendmcp.analysis.tracing.DistributedTracingAnalyzer;
import com.backendmcp.analysis.tracing.DistributedTracingAnalyzer.DistributedTracingAnalysisResult;
import com.backendmcp.analysis.dto.DtoEntityMappingAnalyzer;
import com.backendmcp.analysis.dto.DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult;
import com.backendmcp.analysis.fileupload.FileUploadAnalyzer;
import com.backendmcp.analysis.fileupload.FileUploadAnalyzer.FileUploadAnalysisResult;
import com.backendmcp.analysis.health.HealthAnalyzer;
import com.backendmcp.analysis.health.HealthAnalyzer.HealthAnalysisResult;
import com.backendmcp.analysis.i18n.I18nAnalyzer;
import com.backendmcp.analysis.i18n.I18nAnalyzer.I18nAnalysisResult;
import com.backendmcp.analysis.interceptors.InterceptorsFiltersAnalyzer;
import com.backendmcp.analysis.interceptors.InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult;
import com.backendmcp.analysis.license.LicenseComplianceScanner;
import com.backendmcp.analysis.license.LicenseComplianceScanner.LicenseComplianceAnalysisResult;
import com.backendmcp.analysis.logging.LoggingAnalyzer;
import com.backendmcp.analysis.logging.LoggingAnalyzer.LoggingAnalysisResult;
import com.backendmcp.analysis.memory.MemoryLeakAnalyzer;
import com.backendmcp.analysis.memory.MemoryLeakAnalyzer.MemoryLeakAnalysisResult;
import com.backendmcp.analysis.messaging.MessagingAnalyzer;
import com.backendmcp.analysis.messaging.MessagingAnalyzer.MessagingAnalysisResult;
import com.backendmcp.analysis.resilience.CircuitBreakerAnalyzer;
import com.backendmcp.analysis.resilience.CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult;
import com.backendmcp.analysis.scheduled.ScheduledTasksAnalyzer;
import com.backendmcp.analysis.scheduled.ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult;
import com.backendmcp.analysis.session.SessionCsrfAnalyzer;
import com.backendmcp.analysis.session.SessionCsrfAnalyzer.SessionCsrfAnalysisResult;
import com.backendmcp.analysis.swagger.SwaggerExposureAnalyzer;
import com.backendmcp.analysis.swagger.SwaggerExposureAnalyzer.SwaggerExposureAnalysisResult;
import com.backendmcp.analysis.threading.ThreadPoolAnalyzer;
import com.backendmcp.analysis.threading.ThreadPoolAnalyzer.ThreadPoolAnalysisResult;
import com.backendmcp.analysis.websocket.WebSocketAnalyzer;
import com.backendmcp.analysis.websocket.WebSocketAnalyzer.WebSocketAnalysisResult;
import com.backendmcp.analysis.vulnerability.DependencyVulnerabilityScanner;
import com.backendmcp.analysis.vulnerability.DependencyVulnerabilityScanner.DependencyVulnerabilityAnalysisResult;
import com.backendmcp.analysis.ratelimit.RateLimitingAnalyzer;
import com.backendmcp.analysis.ratelimit.RateLimitingAnalyzer.RateLimitingAnalysisResult;
import com.backendmcp.analysis.retry.RetryTimeoutAnalyzer;
import com.backendmcp.analysis.retry.RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult;
import com.backendmcp.analysis.pagination.PaginationSortingAnalyzer;
import com.backendmcp.analysis.pagination.PaginationSortingAnalyzer.PaginationSortingAnalysisResult;
import com.backendmcp.analysis.versioning.ApiVersioningAnalyzer;
import com.backendmcp.analysis.versioning.ApiVersioningAnalyzer.ApiVersioningAnalysisResult;
import com.backendmcp.analysis.response.ResponseStandardAnalyzer;
import com.backendmcp.analysis.response.ResponseStandardAnalyzer.ResponseStandardAnalysisResult;
import com.backendmcp.analysis.quality.CodeQualityAnalyzer;
import com.backendmcp.analysis.quality.CodeQualityAnalyzer.CodeQualityAnalysisResult;
import com.backendmcp.analysis.multitenancy.MultiTenancyAnalyzer;
import com.backendmcp.analysis.multitenancy.MultiTenancyAnalyzer.MultiTenancyAnalysisResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.*;

/**
 * Consolidated Quality Analyzer MCP tool.
 * Replaces 27 individual analyzers with a single parameterized tool.
 * 
 * Checks available:
 * - config_properties: @ConfigurationProperties binding validation
 * - i18n: MessageSource, hardcoded strings, message properties
 * - rate_limiting: circuit breaker, rate limiter on HTTP clients
 * - logging: SLF4J, System.out, sensitive data in logs
 * - health: Actuator, health indicators, endpoint exposure
 * - db_pool: HikariCP connection pool configuration
 * - session_csrf: Session timeout, CSRF, cookie attributes
 * - cors: CORS configuration, permissive origins
 * - file_upload: Multipart config, size limits, virus scanning
 * - websocket: WebSocket config, authentication, message size
 * - messaging: JMS/Rabbit/Kafka listeners, DLQ, error handlers
 * - scheduled_tasks: @Scheduled, @EnableScheduling, error handling
 * - retry_timeout: @Retryable, @Timeout, backoff, circuit breaker
 * - pagination_sorting: Pageable usage, page size, sort support
 * - auditing_soft_delete: @EnableJpaAuditing, @SQLDelete, auditor
 * - api_versioning: API versioning strategy, deprecated endpoints
 * - backward_compat: Breaking change detection, endpoint paths, enum values
 * - actuator_exposure: Actuator endpoint exposure, sensitive endpoints
 * - swagger_exposure: Swagger UI, API docs exposure, OpenAPI config
 * - interceptors_filters: HandlerInterceptor, Filter, registration, ordering
 * - memory_leaks: ThreadLocal, static collections, unclosed resources
 * - dto_entity_mapping: MapStruct/ModelMapper, unmapped fields, circular refs
 * - response_standard: RFC 7807 Problem Detail, consistent error responses
 * - scan_dependency_vulnerabilities: unpinned versions, LATEST/RELEASE
 * - scan_license_compliance: GPL, LGPL, MIT, Apache, BSD, unknown licenses
 * - code_quality: cyclomatic complexity, long methods, magic numbers, large classes
 * - circuit_breaker: @CircuitBreaker usage, missing fallbacks
 * - distributed_tracing: OpenTelemetry/Sleuth, span annotations, trace ID
 * - multi_tenancy: tenant context, repository filtering, cross-tenant leaks
 * - thread_pools: TaskExecutor config, queue bounds, rejection policies
 */
@Configuration
public class QualityAnalyzerConsolidatedConfig {

    @Bean
    public ToolCallback analyzeQuality() {
        return McpToolsConfig.tool("analyze_quality",
                "Comprehensive code quality and architecture analyzer. Runs selected checks against a Spring Boot backend project. Supports multi-module Maven/Gradle projects.",
                QUALITY_SCHEMA,
                args -> {
                    Path backendRoot = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig config =
                            com.backendmcp.config.ConfigLoader.load(Paths.get((String) args.getOrDefault("configFile", "drift-inspector.yaml")));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    
                    @SuppressWarnings("unchecked")
                    List<String> checks = (List<String>) args.getOrDefault("checks", List.of("all"));
                    String outputFormat = (String) args.getOrDefault("outputFormat", "summary"); // summary, json, detailed
                    boolean parallel = (Boolean) args.getOrDefault("parallel", true);
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    StringBuilder sb = new StringBuilder();
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(backendRoot);
                    List<TargetProject> projectsToAnalyze;
                    if (targetProject.isPresent() && multiModule) {
                        projectsToAnalyze = targetProject.get().allProjects();
                    } else {
                        projectsToAnalyze = List.of(new TargetProject(backendRoot, null, backendRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                    }
                    
                    Map<String, List<Map<String, Object>>> allResults = new LinkedHashMap<>();
                    
                    // Map of check name to analysis function
                    Map<String, java.util.function.Supplier<String>> checkMap = new LinkedHashMap<>();
                    
                    // Tier 1 checks
                    checkMap.put("config_properties", () -> runAnalyzer(() -> new ConfigPropertiesAnalyzer().analyze(backendRoot, config), "Configuration Properties"));
                    checkMap.put("i18n", () -> runAnalyzer(() -> new I18nAnalyzer().analyze(backendRoot, config), "Internationalization"));
                    checkMap.put("rate_limiting", () -> runAnalyzer(() -> new RateLimitingAnalyzer().analyze(backendRoot, config), "Rate Limiting"));
                    checkMap.put("logging", () -> runAnalyzer(() -> new LoggingAnalyzer().analyze(backendRoot, config), "Logging"));
                    checkMap.put("health", () -> runAnalyzer(() -> new HealthAnalyzer().analyze(backendRoot, config), "Health/Actuator"));
                    
                    // Tier 2 Batch 3
                    checkMap.put("db_pool", () -> runAnalyzer(() -> new DbPoolAnalyzer().analyze(backendRoot, config), "Database Connection Pool"));
                    checkMap.put("session_csrf", () -> runAnalyzer(() -> new SessionCsrfAnalyzer().analyze(backendRoot, config), "Session & CSRF"));
                    checkMap.put("cors", () -> runAnalyzer(() -> new CorsAnalyzer().analyze(backendRoot, config), "CORS"));
                    checkMap.put("file_upload", () -> runAnalyzer(() -> new FileUploadAnalyzer().analyze(backendRoot, config), "File Upload"));
                    checkMap.put("websocket", () -> runAnalyzer(() -> new WebSocketAnalyzer().analyze(backendRoot, config), "WebSocket"));
                    
                    // Tier 2 Batch 4
                    checkMap.put("messaging", () -> runAnalyzer(() -> new MessagingAnalyzer().analyze(backendRoot, config), "Messaging"));
                    checkMap.put("scheduled_tasks", () -> runAnalyzer(() -> new ScheduledTasksAnalyzer().analyze(backendRoot, config), "Scheduled Tasks"));
                    checkMap.put("retry_timeout", () -> runAnalyzer(() -> new RetryTimeoutAnalyzer().analyze(backendRoot, config), "Retry/Timeout"));
                    checkMap.put("pagination_sorting", () -> runAnalyzer(() -> new PaginationSortingAnalyzer().analyze(backendRoot, config), "Pagination & Sorting"));
                    checkMap.put("auditing_soft_delete", () -> runAnalyzer(() -> new AuditingSoftDeleteAnalyzer().analyze(backendRoot, config), "Auditing & Soft Delete"));
                    
                    // Tier 2 Batch 5
                    checkMap.put("api_versioning", () -> runAnalyzer(() -> new ApiVersioningAnalyzer().analyze(backendRoot, config), "API Versioning"));
                    checkMap.put("backward_compat", () -> runAnalyzer(() -> new BackwardCompatibilityAnalyzer().analyze(backendRoot, config), "Backward Compatibility"));
                    checkMap.put("actuator_exposure", () -> runAnalyzer(() -> new ActuatorExposureAnalyzer().analyze(backendRoot, config), "Actuator Exposure"));
                    checkMap.put("swagger_exposure", () -> runAnalyzer(() -> new SwaggerExposureAnalyzer().analyze(backendRoot, config), "Swagger Exposure"));
                    checkMap.put("interceptors_filters", () -> runAnalyzer(() -> new InterceptorsFiltersAnalyzer().analyze(backendRoot, config), "Interceptors & Filters"));
                    
                    // Tier 2 Batch 6
                    checkMap.put("memory_leaks", () -> runAnalyzer(() -> new MemoryLeakAnalyzer().analyze(backendRoot, config), "Memory Leaks"));
                    checkMap.put("dto_entity_mapping", () -> runAnalyzer(() -> new DtoEntityMappingAnalyzer().analyze(backendRoot, config), "DTO-Entity Mapping"));
                    checkMap.put("response_standard", () -> runAnalyzer(() -> new ResponseStandardAnalyzer().analyze(backendRoot, config), "Response Standard"));
                    
                    // Tier 3 Batch 1
                    checkMap.put("scan_dependency_vulnerabilities", () -> runAnalyzer(() -> new DependencyVulnerabilityScanner().analyze(backendRoot, config), "Dependency Vulnerabilities"));
                    checkMap.put("scan_license_compliance", () -> runAnalyzer(() -> new LicenseComplianceScanner().analyze(backendRoot, config), "License Compliance"));
                    checkMap.put("code_quality", () -> runAnalyzer(() -> new CodeQualityAnalyzer().analyze(backendRoot, config), "Code Quality"));
                    
                    // Tier 3 Batch 3
                    checkMap.put("circuit_breaker", () -> runAnalyzer(() -> new CircuitBreakerAnalyzer().analyze(backendRoot, config), "Circuit Breaker"));
                    checkMap.put("distributed_tracing", () -> runAnalyzer(() -> new DistributedTracingAnalyzer().analyze(backendRoot, config), "Distributed Tracing"));
                    checkMap.put("multi_tenancy", () -> runAnalyzer(() -> new MultiTenancyAnalyzer().analyze(backendRoot, config), "Multi-Tenancy"));
                    checkMap.put("thread_pools", () -> runAnalyzer(() -> new ThreadPoolAnalyzer().analyze(backendRoot, config), "Thread Pools"));
                    
                    // Run checks for each module
                    for (TargetProject project : projectsToAnalyze) {
                        Path projectPath = project.root();
                        
                        // Determine which checks to run
                        List<String> checksToRun = checks.contains("all") ? new ArrayList<>(checkMap.keySet()) : checks;
                        
                        List<Map<String, Object>> moduleResults = new ArrayList<>();
                        
                        for (String check : checksToRun) {
                            try {
                                java.util.function.Supplier<String> fn = checkMap.get(check);
                                if (fn != null) {
                                    String result = fn.get();
                                    moduleResults.add(Map.of(
                                        "check", check,
                                        "result", result
                                    ));
                                } else {
                                    moduleResults.add(Map.of(
                                        "check", check,
                                        "result", "ERROR: Unknown check"
                                    ));
                                }
                            } catch (Exception e) {
                                moduleResults.add(Map.of(
                                    "check", check,
                                    "result", "ERROR: " + e.getMessage()
                                ));
                            }
                        }
                        
                        allResults.put(project.name(), moduleResults);
                    }
                    
                    // Format output
                    if (outputFormat.equals("json")) {
                        return toJson(allResults);
                    } else {
                        for (Map.Entry<String, List<Map<String, Object>>> entry : allResults.entrySet()) {
                            sb.append("=== Module: ").append(entry.getKey()).append(" ===\n");
                            for (Map<String, Object> checkResult : entry.getValue()) {
                                sb.append("=== ").append(checkResult.get("check").toString().toUpperCase().replace("_", " ")).append(" ===\n");
                                sb.append(checkResult.get("result")).append("\n\n");
                            }
                        }
                        return sb.toString();
                    }
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    private String runAnalyzer(java.util.function.Supplier<Object> analyzer, String name) {
        try {
            Object result = analyzer.get();
            java.lang.reflect.Method toSummary = result.getClass().getMethod("toSummary");
            return (String) toSummary.invoke(result);
        } catch (Exception e) {
            return "ERROR running " + name + ": " + e.getMessage();
        }
    }

    private String toJson(Object obj) { return McpToolsConfig.serialize(obj); }

    public static final String QUALITY_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "backendRoot": { "type": "string", "description": "Path to backend source root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
            "checks": { 
              "type": "array", 
              "description": "List of checks to run, or [\"all\"] for everything",
              "items": { 
                "type": "string",
                "enum": ["all", "config_properties", "i18n", "rate_limiting", "logging", "health", "db_pool", "session_csrf", "cors", "file_upload", "websocket", "messaging", "scheduled_tasks", "retry_timeout", "pagination_sorting", "auditing_soft_delete", "api_versioning", "backward_compat", "actuator_exposure", "swagger_exposure", "interceptors_filters", "memory_leaks", "dto_entity_mapping", "response_standard", "scan_dependency_vulnerabilities", "scan_license_compliance", "code_quality", "circuit_breaker", "distributed_tracing", "multi_tenancy", "thread_pools"]
              },
              "default": ["all"]
            },
            "outputFormat": { "type": "string", "description": "Output format: summary, json, detailed", "enum": ["summary", "json", "detailed"], "default": "summary" },
            "parallel": { "type": "boolean", "description": "Run checks in parallel (default: true)", "default": true },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["backendRoot"]
        }""";
}