package com.backendmcp.mcp;

import com.backendmcp.incremental.AnalysisCache;
import com.backendmcp.platform.TargetProject;
import com.backendmcp.spring.SpringBeanAnalyzer;
import com.backendmcp.spring.SpringConfigValidator;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Spring Boot specific MCP tools for bean analysis, endpoint discovery,
 * configuration validation, and Vaadin cross-tier verification.
 */
@Configuration
public class SpringToolsConfig {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final AnalysisCache SHARED_CACHE = AnalysisCache.createDefault(Paths.get("."));

    @Bean
    public ToolCallback springFindBeans() {
        return McpToolsConfig.tool("spring_find_beans",
                "Find all Spring beans (@Component, @Service, @Repository, @Configuration, @Bean) with their dependencies, types, and source locations. Optionally detect circular dependencies. Supports multi-module Maven/Gradle projects.",
                SPRING_PROJECT_SCHEMA,
                args -> {
                    Path projectPath = Paths.get((String) args.get("project_path"));
                    boolean includeDependencies = (Boolean) args.getOrDefault("include_dependencies", true);
                    boolean includeCycles = (Boolean) args.getOrDefault("include_cycles", false);
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(projectPath);
                    if (targetProject.isPresent() && multiModule) {
                        List<TargetProject> allProjects = targetProject.get().allProjects();
                        for (TargetProject module : allProjects) {
                            SpringBeanAnalyzer analyzer = new SpringBeanAnalyzer(module.root(), SHARED_CACHE);
                            SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(
                                module.root(), includeDependencies, includeCycles, SHARED_CACHE, mcpConfig);
                            allResults.add(Map.of(
                                "module", module.name(),
                                "modulePath", module.root().toString(),
                                "beans", analysis.beans(),
                                "endpoints", analysis.endpoints(),
                                "cycles", analysis.cycles()
                            ));
                        }
                    } else {
                        SpringBeanAnalyzer analyzer = new SpringBeanAnalyzer(projectPath, SHARED_CACHE);
                        SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(
                            projectPath, includeDependencies, includeCycles, SHARED_CACHE, mcpConfig);
                        allResults.add(Map.of(
                            "module", projectPath.getFileName().toString(),
                            "modulePath", projectPath.toString(),
                            "beans", analysis.beans(),
                            "endpoints", analysis.endpoints(),
                            "cycles", analysis.cycles()
                        ));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback springFindEndpoints() {
        return McpToolsConfig.tool("spring_find_endpoints",
                "Find all REST endpoints (@RestController, @Controller, @RequestMapping, @GetMapping, @PostMapping, etc.) with HTTP method, path, controller class, method signature, parameters. Supports multi-module Maven/Gradle projects.",
                SPRING_PROJECT_SCHEMA,
                args -> {
                    Path projectPath = Paths.get((String) args.get("project_path"));
                    boolean groupByController = (Boolean) args.getOrDefault("group_by_controller", true);
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(projectPath);
                    if (targetProject.isPresent() && multiModule) {
                        List<TargetProject> allProjects = targetProject.get().allProjects();
                        for (TargetProject module : allProjects) {
                            SpringBeanAnalyzer analyzer = new SpringBeanAnalyzer(module.root(), SHARED_CACHE);
                            SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(
                                module.root(), false, false, SHARED_CACHE);
                            
                            Map<String, Object> moduleResult = new LinkedHashMap<>();
                            moduleResult.put("module", module.name());
                            moduleResult.put("modulePath", module.root().toString());
                            if (groupByController) {
                                moduleResult.put("endpoints", groupEndpointsByController(analysis.endpoints()));
                            } else {
                                moduleResult.put("endpoints", analysis.endpoints());
                            }
                            allResults.add(moduleResult);
                        }
                    } else {
                        SpringBeanAnalyzer analyzer = new SpringBeanAnalyzer(projectPath, SHARED_CACHE);
                        SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(
                            projectPath, false, false, SHARED_CACHE);
                        Map<String, Object> moduleResult = new LinkedHashMap<>();
                        moduleResult.put("module", projectPath.getFileName().toString());
                        moduleResult.put("modulePath", projectPath.toString());
                        if (groupByController) {
                            moduleResult.put("endpoints", groupEndpointsByController(analysis.endpoints()));
                        } else {
                            moduleResult.put("endpoints", analysis.endpoints());
                        }
                        allResults.add(moduleResult);
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback springValidateConfig() {
        return McpToolsConfig.tool("spring_validate_config",
                "Validate application.yml/application.properties against Spring Boot configuration metadata. Returns errors, warnings, unknown properties, and missing required properties. Supports multi-module Maven/Gradle projects.",
                SPRING_CONFIG_SCHEMA,
                args -> {
                    Path projectPath = Paths.get((String) args.get("project_path"));
                    String profile = (String) args.getOrDefault("profile", "");
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(projectPath);
                    if (targetProject.isPresent() && multiModule) {
                        List<TargetProject> allProjects = targetProject.get().allProjects();
                        for (TargetProject module : allProjects) {
                            SpringConfigValidator validator = new SpringConfigValidator(SHARED_CACHE);
                            SpringConfigValidator.ConfigValidationResult result = validator.validate(module.root(), profile, SHARED_CACHE);
                            allResults.add(Map.of(
                                "module", module.name(),
                                "modulePath", module.root().toString(),
                                "valid", result.valid(),
                                "errors", result.errors(),
                                "warnings", result.warnings(),
                                "unknownProperties", result.unknownProperties(),
                                "missingRequired", result.missingRequired()
                            ));
                        }
                    } else {
                        SpringConfigValidator validator = new SpringConfigValidator(SHARED_CACHE);
                        SpringConfigValidator.ConfigValidationResult result = validator.validate(projectPath, profile, SHARED_CACHE);
                        allResults.add(Map.of(
                            "module", projectPath.getFileName().toString(),
                            "modulePath", projectPath.toString(),
                            "valid", result.valid(),
                            "errors", result.errors(),
                            "warnings", result.warnings(),
                            "unknownProperties", result.unknownProperties(),
                            "missingRequired", result.missingRequired()
                        ));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback springAnalyzeVaadinRoutes() {
        return McpToolsConfig.tool("spring_analyze_vaadin_routes",
                "Analyze Vaadin views (@Route, @PageTitle, @RouteAlias) and their navigation structure. Returns view hierarchy, route paths, parent layouts, and missing backend endpoints for cross-tier verification. Supports multi-module Maven/Gradle projects.",
                VAADIN_BACKEND_SCHEMA,
                args -> {
                    Path vaadinPath = Paths.get((String) args.get("project_path"));
                    Path backendPath = Paths.get((String) args.get("backend_path"));
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    
                    Map<String, Object> result = new LinkedHashMap<>();
                    
                    // Analyze Vaadin views
                    VaadinAnalyzer vaadinAnalyzer = new VaadinAnalyzer();
                    com.backendmcp.vaadin.VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinPath);
                    
                    // Analyze Spring Boot backend endpoints - multi-module support
                    List<Map<String, Object>> backendModules = new ArrayList<>();
                    Set<String> allBackendPaths = new HashSet<>();
                    
                    Optional<TargetProject> backendProject = TargetProject.discover(backendPath);
                    if (backendProject.isPresent() && multiModule) {
                        List<TargetProject> allProjects = backendProject.get().allProjects();
                        for (TargetProject module : allProjects) {
                            SpringBeanAnalyzer backendAnalyzer = new SpringBeanAnalyzer(module.root());
                            SpringBeanAnalyzer.SpringBeanAnalysis backendAnalysis = backendAnalyzer.analyzeSpringBeans(
                                module.root(), false, false);
                            allBackendPaths.addAll(backendAnalysis.endpoints().stream()
                                .map(SpringBeanAnalyzer.SpringEndpoint::path)
                                .collect(Collectors.toSet()));
                            backendModules.add(Map.of(
                                "module", module.name(),
                                "modulePath", module.root().toString(),
                                "endpoints", backendAnalysis.endpoints().size()
                            ));
                        }
                    } else {
                        SpringBeanAnalyzer backendAnalyzer = new SpringBeanAnalyzer(backendPath);
                        SpringBeanAnalyzer.SpringBeanAnalysis backendAnalysis = backendAnalyzer.analyzeSpringBeans(
                            backendPath, false, false);
                        allBackendPaths.addAll(backendAnalysis.endpoints().stream()
                            .map(SpringBeanAnalyzer.SpringEndpoint::path)
                            .collect(Collectors.toSet()));
                        backendModules.add(Map.of(
                            "module", backendPath.getFileName().toString(),
                            "modulePath", backendPath.toString(),
                            "endpoints", backendAnalysis.endpoints().size()
                        ));
                    }
                    
                    result.put("vaadinViews", vaadinModel.views().size());
                    result.put("backendModules", backendModules);
                    result.put("totalBackendEndpoints", allBackendPaths.size());
                    
                    List<Map<String, Object>> mappings = new ArrayList<>();
                    for (com.backendmcp.vaadin.VaadinView view : vaadinModel.views()) {
                        Map<String, Object> mapping = new LinkedHashMap<>();
                        mapping.put("view", view.viewClass());
                        mapping.put("route", view.routePath());
                        mapping.put("injectedServices", view.injectedServices());
                        mapping.put("hasBackendEndpoint", allBackendPaths.contains(view.routePath()));
                        mappings.add(mapping);
                    }
                    result.put("mappings", mappings);
                    
                    return toJson(result);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    private Map<String, Object> groupEndpointsByController(
            java.util.List<SpringBeanAnalyzer.SpringEndpoint> endpoints) {
        Map<String, List<Map<String, Object>>> grouped = new LinkedHashMap<>();
        for (SpringBeanAnalyzer.SpringEndpoint e : endpoints) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("method", e.methodName());
            m.put("httpMethod", e.httpMethod());
            m.put("path", e.path());
            m.put("returnType", e.returnType());
            m.put("params", IntStream.range(0, e.paramNames().size())
                .mapToObj(i -> Map.of(
                    "name", e.paramNames().get(i),
                    "type", e.paramTypes().get(i),
                    "annotation", e.paramAnnotations().get(i)
                )).collect(Collectors.toList()));
            m.put("serviceCalled", e.serviceCalled());
            grouped.computeIfAbsent(e.controllerClass(), k -> new ArrayList<>()).add(m);
        }
        return new LinkedHashMap<>(grouped);
    }

    private String toJson(Object obj) { return McpToolsConfig.serialize(obj); }
    
    /**
     * Test helper to invoke spring_find_beans programmatically.
     */
    public static String invokeSpringFindBeans(Path projectPath, boolean includeDependencies, boolean includeCycles, boolean multiModule) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"project_path\":\"").append(projectPath.toString()).append("\",");
        sb.append("\"include_dependencies\":").append(includeDependencies).append(",");
        sb.append("\"include_cycles\":").append(includeCycles).append(",");
        sb.append("\"multi_module\":").append(multiModule);
        sb.append("}");
        
        // Create a mock tool callback and invoke it
        try {
            // Use the same logic as the bean but without the MCP wrapper
            List<Map<String, Object>> allResults = new ArrayList<>();
            
            Optional<TargetProject> targetProject = TargetProject.discover(projectPath);
            List<TargetProject> projectsToAnalyze;
            if (targetProject.isPresent() && multiModule) {
                projectsToAnalyze = targetProject.get().allProjects();
            } else {
                projectsToAnalyze = List.of(new TargetProject(projectPath, null, projectPath.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
            }
            
            com.backendmcp.config.DriftInspectorConfig mcpConfig = new com.backendmcp.config.DriftInspectorConfig();
            for (TargetProject project : projectsToAnalyze) {
                SpringBeanAnalyzer analyzer = new SpringBeanAnalyzer(project.root(), SHARED_CACHE);
                SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(
                    project.root(), includeDependencies, includeCycles, SHARED_CACHE, mcpConfig);
                allResults.add(Map.of(
                    "module", project.name(),
                    "modulePath", project.root().toString(),
                    "beans", analysis.beans(),
                    "endpoints", analysis.endpoints(),
                    "cycles", analysis.cycles()
                ));
            }
            
            return MAPPER.writeValueAsString(Map.of("modules", allResults));
        } catch (Exception e) {
            return McpToolsConfig.errorJson("TOOL_EXECUTION_ERROR", e.getMessage());
        }
    }

    public static final String SPRING_PROJECT_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "project_path": { "type": "string", "description": "Path to Spring Boot project root" },
            "include_dependencies": { "type": "boolean", "default": true },
            "include_cycles": { "type": "boolean", "default": false }
          },
          "required": ["project_path"]
        }""";

    public static final String SPRING_CONFIG_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "project_path": { "type": "string" },
            "profile": { "type": "string", "default": "" }
          },
          "required": ["project_path"]
        }""";

    public static final String VAADIN_BACKEND_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "project_path": { "type": "string", "description": "Path to Vaadin project root" },
            "backend_path": { "type": "string", "description": "Path to Spring Boot backend root" }
          },
          "required": ["project_path", "backend_path"]
        }""";
}