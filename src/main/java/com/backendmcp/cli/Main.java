package com.backendmcp.cli;

import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.model.DriftReport;
import com.backendmcp.report.JsonReportGenerator;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Callable;

@Command(name = "vaadin-backend-drift-inspector", mixinStandardHelpOptions = true, version = "1.0.0",
    description = "Vaadin Backend Drift Inspector - Detects drift between Spring backend and Vaadin views")
public class Main implements Callable<Integer> {

    @Option(names = {"-v", "--verbose"}, description = "Enable verbose logging")
    boolean verbose;

    @Option(names = {"--backend-path"}, description = "Path to Spring backend source code", required = true)
    Path backendPath;

    @Option(names = {"--vaadin-path"}, description = "Path to Vaadin views/components source code", required = true)
    Path vaadinPath;

    @Option(names = {"--output"}, description = "Output report path", defaultValue = "drift-report.json")
    Path outputPath;

    @Option(names = {"--config"}, description = "Path to drift-inspector.yaml config file")
    Path configPath;

    @Option(names = {"--init-config"}, description = "Generate a template config file at the given path")
    Path initConfigPath;

    public static void main(String[] args) {
        int exitCode = new CommandLine(new Main()).execute(args);
        System.exit(exitCode);
    }

    @Override
    public Integer call() {
        try {
            if (initConfigPath != null) {
                ConfigLoader.writeTemplate(initConfigPath);
                System.out.println("Template config written to: " + initConfigPath);
                return 0;
            }
            
            runAnalysis(backendPath, vaadinPath, outputPath, configPath, verbose);
            return 0;
        } catch (Exception e) {
            System.err.println("Analysis failed: " + e.getMessage());
            if (verbose) e.printStackTrace();
            return 1;
        }
    }

    public void initConfig(Path configFile, Path backendPath, Path vaadinPath) throws Exception {
        ConfigLoader.writeTemplate(configFile);
    }

    private void runAnalysis(Path backendPath, Path vaadinPath, Path outputPath, Path configPath, boolean verbose) throws Exception {
        if (verbose) System.out.println("Starting Vaadin-Backend drift analysis...");
        if (verbose) System.out.println("Backend: " + backendPath);
        if (verbose) System.out.println("Vaadin: " + vaadinPath);

        // Load config - use config file path if provided, otherwise use backend path as working dir
        Path configSource = configPath != null ? configPath : backendPath;
        DriftInspectorConfig config = ConfigLoader.load(configSource);
        
        if (verbose) System.out.println("Config loaded: " + (configPath != null ? configPath : "defaults"));

        DriftDetector detector = new DriftDetector(config);
        DriftReport report = detector.detect(backendPath, vaadinPath);

        JsonReportGenerator generator = new JsonReportGenerator();
        generator.write(report, outputPath.toFile());
        System.out.println("Report written to: " + outputPath);

        if (verbose) {
            System.out.println("Analysis complete.");
            System.out.println("Orphaned Vaadin bindings: " + report.orphanedVaadinBindings().size());
            System.out.println("Missing UI for backend features: " + report.missingUiForBackendFeatures().size());
            System.out.println("Structural issues: " + report.structuralIssues().size());
        }
        
        // Exit with non-zero if critical issues found
        boolean hasCritical = report.orphanedVaadinBindings().stream()
            .anyMatch(b -> b.severity() == com.backendmcp.model.OrphanedBinding.Severity.CRITICAL);
        if (hasCritical) {
            System.err.println("CRITICAL issues found!");
            System.exit(2);
        }
    }
}
