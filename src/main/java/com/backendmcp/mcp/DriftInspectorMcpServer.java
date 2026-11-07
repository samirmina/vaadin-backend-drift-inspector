package com.backendmcp.mcp;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
import com.backendmcp.backend.EntityField;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.incremental.IncrementalAnalyzer;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.capability.CapabilityMapAnalyzer;
import com.backendmcp.capability.CapabilityMapReport;
import com.backendmcp.security.SecurityIntentAnalyzer;
import com.backendmcp.security.SecurityIntentReport;
import com.backendmcp.vaadin.UserFlowAnalyzer;
import com.backendmcp.vaadin.UserFlowReport;
import com.backendmcp.dataflow.DataFlowAnalyzer;
import com.backendmcp.dataflow.DataFlowReport;

import io.modelcontextprotocol.json.McpJsonMapper;
import com.backendmcp.mcp.Jackson2McpJsonMapper;

import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class DriftInspectorMcpServer {

    private final DriftInspectorConfig config;
    private final Path backendRoot;
    private final Path vaadinRoot;
    private final Path cacheDir;

    public DriftInspectorMcpServer(DriftInspectorConfig config, Path backendRoot, Path vaadinRoot, Path cacheDir) {
        this.config = config;
        this.backendRoot = backendRoot;
        this.vaadinRoot = vaadinRoot;
        this.cacheDir = cacheDir;
    }

    public void run() throws IOException {
        McpJsonMapper jsonMapper = new Jackson2McpJsonMapper();

        io.modelcontextprotocol.server.transport.StdioServerTransportProvider transportProvider = 
            new io.modelcontextprotocol.server.transport.StdioServerTransportProvider(
                jsonMapper,
                System.in,
                System.out
            );

        io.modelcontextprotocol.server.McpServer.sync(transportProvider)
            .serverInfo(io.modelcontextprotocol.spec.McpSchema.Implementation.builder("drift-inspector", "1.0.0").build())
            .tools(List.of(
                io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification.builder()
                    .tool(io.modelcontextprotocol.spec.McpSchema.Tool.builder()
                        .name("detect_drift")
                        .description("Detect drift between Spring Boot backend and Vaadin views")
                        .inputSchema(Map.of(
                            "type", "object",
                            "properties", Map.of(
                                "incremental", Map.of("type", "boolean", "description", "Enable incremental analysis", "default", false)
                            )
                        ))
                        .build())
                    .callHandler((exchange, request) -> {
                        try {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent(runDriftDetection(request.arguments()))))
                                .isError(false)
                                .build();
                        } catch (Exception e) {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent("Error: " + e.getMessage())))
                                .isError(true)
                                .build();
                        }
                    })
                    .build(),
                io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification.builder()
                    .tool(io.modelcontextprotocol.spec.McpSchema.Tool.builder()
                        .name("analyze_backend")
                        .description("Analyze Spring Boot backend (controllers, services, entities, DTOs, enums)")
                        .inputSchema(Map.of("type", "object", "properties", Map.of()))
                        .build()
                    )
                    .callHandler((exchange, request) -> {
                        try {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent(runBackendAnalysis())))
                                .isError(false)
                                .build();
                        } catch (Exception e) {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent("Error: " + e.getMessage())))
                                .isError(true)
                                .build();
                        }
                    })
                    .build(),
                io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification.builder()
                    .tool(io.modelcontextprotocol.spec.McpSchema.Tool.builder()
                        .name("analyze_vaadin")
                        .description("Analyze Vaadin views (routes, components, binders, grids, navigation)")
                        .inputSchema(Map.of("type", "object", "properties", Map.of()))
                        .build()
                    )
                    .callHandler((exchange, request) -> {
                        try {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent(runVaadinAnalysis())))
                                .isError(false)
                                .build();
                        } catch (Exception e) {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent("Error: " + e.getMessage())))
                                .isError(true)
                                .build();
                        }
                    })
                    .build(),
                io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification.builder()
                    .tool(io.modelcontextprotocol.spec.McpSchema.Tool.builder()
                        .name("generate_capability_map")
                        .description("Generate C4 capability map (Mermaid diagram for draw.io)")
                        .inputSchema(Map.of("type", "object", "properties", Map.of()))
                        .build()
                    )
                    .callHandler((exchange, request) -> {
                        try {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent(runCapabilityMap())))
                                .isError(false)
                                .build();
                        } catch (Exception e) {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent("Error: " + e.getMessage())))
                                .isError(true)
                                .build();
                        }
                    })
                    .build(),
                io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification.builder()
                    .tool(io.modelcontextprotocol.spec.McpSchema.Tool.builder()
                        .name("security_scan")
                        .description("Run security intent analysis (8 categories: auth, CSRF, CORS, SQLi, data exposure, etc.)")
                        .inputSchema(Map.of("type", "object", "properties", Map.of()))
                        .build()
                    )
                    .callHandler((exchange, request) -> {
                        try {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent(runSecurityScan())))
                                .isError(false)
                                .build();
                        } catch (Exception e) {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent("Error: " + e.getMessage())))
                                .isError(true)
                                .build();
                        }
                    })
                    .build(),
                io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification.builder()
                    .tool(io.modelcontextprotocol.spec.McpSchema.Tool.builder()
                        .name("analyze_dataflow")
                        .description("Analyze data flow: N+1 queries, missing @Transactional, lazy loading issues")
                        .inputSchema(Map.of("type", "object", "properties", Map.of()))
                        .build()
                    )
                    .callHandler((exchange, request) -> {
                        try {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent(runDataflowAnalysis())))
                                .isError(false)
                                .build();
                        } catch (Exception e) {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent("Error: " + e.getMessage())))
                                .isError(true)
                                .build();
                        }
                    })
                    .build(),
                io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification.builder()
                    .tool(io.modelcontextprotocol.spec.McpSchema.Tool.builder()
                        .name("analyze_user_flow")
                        .description("Generate user flow navigation graph (Mermaid diagram)")
                        .inputSchema(Map.of("type", "object", "properties", Map.of()))
                        .build()
                    )
                    .callHandler((exchange, request) -> {
                        try {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent(runUserFlowAnalysis())))
                                .isError(false)
                                .build();
                        } catch (Exception e) {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent("Error: " + e.getMessage())))
                                .isError(true)
                                .build();
                        }
                    })
                    .build(),
                io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification.builder()
                    .tool(io.modelcontextprotocol.spec.McpSchema.Tool.builder()
                        .name("full_analysis")
                        .description("Run complete analysis with all modules enabled")
                        .inputSchema(Map.of(
                            "type", "object",
                            "properties", Map.of(
                                "incremental", Map.of("type", "boolean", "default", false),
                                "capabilityMap", Map.of("type", "boolean", "default", true),
                                "securityScan", Map.of("type", "boolean", "default", true),
                                "userFlow", Map.of("type", "boolean", "default", true)
                            )
                        ))
                        .build()
                    )
                    .callHandler((exchange, request) -> {
                        try {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent(runFullAnalysis(request.arguments()))))
                                .isError(false)
                                .build();
                        } catch (Exception e) {
                            return io.modelcontextprotocol.spec.McpSchema.CallToolResult.builder()
                                .content(List.of(new io.modelcontextprotocol.spec.McpSchema.TextContent("Error: " + e.getMessage())))
                                .isError(true)
                                .build();
                        }
                    })
                    .build()
            ))
            .build();
    }

    private String runDriftDetection(Map<String, Object> args) throws IOException {
        boolean incremental = Boolean.TRUE.equals(args.get("incremental"));

        if (incremental) {
            try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
                com.backendmcp.model.DriftReport report = analyzer.analyzeIncremental(backendRoot, vaadinRoot);
                return formatDriftReport(report);
            }
        } else {
            com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(config);
            com.backendmcp.model.DriftReport report = detector.detect(backendRoot, vaadinRoot);
            return formatDriftReport(report);
        }
    }

    private String runBackendAnalysis() throws IOException {
        BackendAnalyzer analyzer = new BackendAnalyzer(backendRoot);
        BackendModel model = analyzer.analyze(backendRoot);
        return formatBackendModel(model);
    }

    private String runVaadinAnalysis() throws IOException {
        VaadinAnalyzer analyzer = new VaadinAnalyzer();
        com.backendmcp.vaadin.VaadinModel model = analyzer.analyze(vaadinRoot);
        return formatVaadinModel(model);
    }

    private String runCapabilityMap() throws IOException {
        CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(backendRoot, vaadinRoot);
        CapabilityMapReport report = analyzer.analyze(backendRoot, vaadinRoot);
        return analyzer.toC4Mermaid(report);
    }

    private String runSecurityScan() throws IOException {
        SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(backendRoot);
        com.backendmcp.security.SecurityIntentReport report = analyzer.analyze(backendRoot);
        return formatSecurityReport(report);
    }

    private String runDataflowAnalysis() throws IOException {
        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendRoot, vaadinRoot);
        com.backendmcp.dataflow.DataFlowReport report = analyzer.analyze(backendRoot, vaadinRoot);
        return formatDataFlowReport(report);
    }

    private String runUserFlowAnalysis() throws IOException {
        UserFlowAnalyzer analyzer = new UserFlowAnalyzer();
        com.backendmcp.vaadin.UserFlowReport report = analyzer.analyze(vaadinRoot);
        return report.toMermaid();
    }

    private String runFullAnalysis(Map<String, Object> args) throws IOException {
        boolean incremental = Boolean.TRUE.equals(args.get("incremental"));
        boolean capabilityMap = Boolean.TRUE.equals(args.get("capabilityMap"));
        boolean securityScan = Boolean.TRUE.equals(args.get("securityScan"));
        boolean userFlow = Boolean.TRUE.equals(args.get("userFlow"));

        StringBuilder result = new StringBuilder();

        if (incremental) {
            try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
                com.backendmcp.model.DriftReport report = analyzer.analyzeIncremental(backendRoot, vaadinRoot);
                result.append("=== Drift Report ===\n").append(formatDriftReport(report)).append("\n");
            }
        } else {
            com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(config);
            com.backendmcp.model.DriftReport report = detector.detect(backendRoot, vaadinRoot);
            result.append("=== Drift Report ===\n").append(formatDriftReport(report)).append("\n");
        }

        CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(backendRoot, vaadinRoot);
        CapabilityMapReport report = analyzer.analyze(backendRoot, vaadinRoot);
        result.append("\n=== Capability Map (C4 Mermaid) ===\n")
              .append(analyzer.toC4Mermaid(report))
              .append("\n");

        SecurityIntentAnalyzer secAnalyzer = new SecurityIntentAnalyzer(backendRoot);
        com.backendmcp.security.SecurityIntentReport secReport = secAnalyzer.analyze(backendRoot);
        result.append("\n=== Security Scan ===\n")
              .append(formatSecurityReport(secReport)).append("\n");

        UserFlowAnalyzer ufAnalyzer = new UserFlowAnalyzer();
        com.backendmcp.vaadin.UserFlowReport ufReport = ufAnalyzer.analyze(vaadinRoot);
        result.append("\n=== User Flow ===\n")
              .append(ufReport.toMermaid()).append("\n");

        return result.toString();
    }

    // Formatting methods
    private String formatDriftReport(com.backendmcp.model.DriftReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("Orphaned Vaadin Bindings: ").append(report.orphanedVaadinBindings().size()).append("\n");
        sb.append("Missing UI for Backend Features: ").append(report.missingUiForBackendFeatures().size()).append("\n");
        sb.append("Structural Issues: ").append(report.structuralIssues().size()).append("\n");
        sb.append("Summary: ").append(report.summary()).append("\n");
        return sb.toString();
    }

    private String formatBackendModel(BackendModel model) {
        StringBuilder sb = new StringBuilder();
        sb.append("Endpoints: ").append(model.endpoints().size()).append("\n");
        sb.append("Service Methods: ").append(model.serviceMethods().size()).append("\n");
        sb.append("Entity Fields: ").append(model.entityFields().size()).append("\n");
        sb.append("DTOs: ").append(model.dtos().size()).append("\n");
        sb.append("Enums: ").append(model.enums().size()).append("\n");
        return sb.toString();
    }

    private String formatVaadinModel(com.backendmcp.vaadin.VaadinModel model) {
        StringBuilder sb = new StringBuilder();
        sb.append("Views: ").append(model.views().size()).append("\n");
        sb.append("Components: ").append(model.components().size()).append("\n");
        sb.append("Binders: ").append(model.binders().size()).append("\n");
        sb.append("Grids: ").append(model.grids().size()).append("\n");
        sb.append("Navigation Items: ").append(model.navigation().size()).append("\n");
        return sb.toString();
    }

    private String formatSecurityReport(com.backendmcp.security.SecurityIntentReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("Total findings: ").append(report.getTotalFindings()).append("\n");
        sb.append("Critical: ").append(report.getCriticalCount())
          .append(", High: ").append(report.getHighCount())
          .append(", Medium: ").append(report.getMediumCount())
          .append(", Low: ").append(report.getLowCount()).append("\n");
        for (var f : report.getFindings()) {
            sb.append("  [").append(f.getSeverity()).append("] ")
              .append(f.getCategory()).append(": ")
              .append(f.getDescription()).append("\n");
        }
        return sb.toString();
    }

    private String formatDataFlowReport(com.backendmcp.dataflow.DataFlowReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("Traces: ").append(report.getTotalTraces()).append("\n");
        sb.append("Issues: ").append(report.getTotalIssues()).append("\n");
        for (var i : report.getIssues()) {
            sb.append("  [").append(i.getSeverity()).append("] ")
              .append(i.getType()).append(": ")
              .append(i.getDescription()).append("\n");
        }
        return sb.toString();
    }
}
