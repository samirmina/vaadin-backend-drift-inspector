package com.backendmcp;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.model.DriftReport;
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
import com.backendmcp.mcp.DriftInspectorMcpServer;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Callable;

@Command(name = "drift-inspector", mixinStandardHelpOptions = true, version = "1.0.0",
    description = "Backend-Driven Drift & Cleanup Inspector for Spring Boot + Vaadin")
public class Main implements Callable<Integer> {

    @Parameters(index = "0", description = "Backend source root", defaultValue = "backend")
    Path backendRoot;

    @Parameters(index = "1", description = "Vaadin source root", defaultValue = "vaadin")
    Path vaadinRoot;

    @Option(names = {"-c", "--config"}, description = "Config file path", defaultValue = "drift-inspector.yaml")
    Path configFile;

    @Option(names = {"-o", "--output"}, description = "Output format (json, text, mermaid)", defaultValue = "text")
    String outputFormat;

    @Option(names = {"--incremental"}, description = "Enable incremental analysis with caching")
    boolean incremental;

    @Option(names = {"--cache-dir"}, description = "Cache directory for incremental mode", defaultValue = ".drift-cache")
    Path cacheDir;

    @Option(names = {"--capability-map"}, description = "Generate capability map (C4 diagram)")
    boolean capabilityMap;

    @Option(names = {"--security-scan"}, description = "Run security intent analysis")
    boolean securityScan;

    @Option(names = {"--user-flow"}, description = "Generate user flow diagram")
    boolean userFlow;

    @Option(names = {"--mcp"}, description = "Run as MCP server (stdio transport)")
    boolean mcpServer;

    @Override
    public Integer call() throws Exception {
        DriftInspectorConfig config = ConfigLoader.load(configFile);

        if (mcpServer) {
            System.err.println("Starting Drift Inspector MCP server (stdio transport)...");
            DriftInspectorMcpServer mcpServer = new DriftInspectorMcpServer(config, backendRoot, vaadinRoot, cacheDir);
            mcpServer.run();
            return 0;
        }

        if (incremental) {
            System.out.println("Running incremental analysis...");
            try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
                var report = analyzer.analyzeIncremental(backendRoot, vaadinRoot);
                printReport(report);
            }
        } else {
            System.out.println("Running full analysis...");
            DriftDetector detector = new DriftDetector(config);
            var report = detector.detect(backendRoot, vaadinRoot);
            printReport(report);
        }

        if (capabilityMap) {
            System.out.println("\nGenerating capability map...");
            CapabilityMapAnalyzer capAnalyzer = new CapabilityMapAnalyzer(backendRoot, vaadinRoot);
            var capReport = capAnalyzer.analyze(backendRoot, vaadinRoot);
            System.out.println(new com.backendmcp.capability.CapabilityMapAnalyzer(backendRoot, vaadinRoot).toC4Mermaid(capReport));
        }

        if (securityScan) {
            System.out.println("\nRunning security scan...");
            SecurityIntentAnalyzer secAnalyzer = new SecurityIntentAnalyzer(backendRoot);
            var secReport = secAnalyzer.analyze(backendRoot);
            System.out.println("Total findings: " + secReport.getTotalFindings());
            System.out.println("Critical: " + secReport.getCriticalCount() + 
                ", High: " + secReport.getHighCount() + 
                ", Medium: " + secReport.getMediumCount() + 
                ", Low: " + secReport.getLowCount());
        }

        if (userFlow) {
            System.out.println("\nGenerating user flow...");
            var ufAnalyzer = new com.backendmcp.vaadin.UserFlowAnalyzer();
            var ufReport = ufAnalyzer.analyze(vaadinRoot);
            System.out.println(ufReport.toMermaid());
        }

        return 0;
    }

    private void printReport(com.backendmcp.model.DriftReport report) {
        System.out.println("\n=== Drift Report ===");
        System.out.println("Orphaned Vaadin Bindings: " + report.orphanedVaadinBindings().size());
        System.out.println("Missing UI for Backend Features: " + report.missingUiForBackendFeatures().size());
        System.out.println("Structural Issues: " + report.structuralIssues().size());
        System.out.println("Summary: " + report.summary());
    }

    public static void main(String[] args) {
        int exitCode = new picocli.CommandLine(new Main()).execute(args);
        System.exit(exitCode);
    }
}
