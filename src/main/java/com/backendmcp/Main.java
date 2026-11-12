package com.backendmcp;

import com.backendmcp.analysis.OpenApiAnalyzer;
import com.backendmcp.analysis.OpenApiValidator;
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
import com.backendmcp.security.SecretsScanner;
import com.backendmcp.vaadin.NavigationAnalyzer;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.dataflow.DataFlowAnalyzer;
import com.backendmcp.dataflow.DataFlowReport;
import com.backendmcp.report.JsonReportGenerator;
import com.backendmcp.testgen.TestGeneratorCLI;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Callable;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;

import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import com.backendmcp.mcp.McpServerApplication;

@Command(name = "drift-inspector", mixinStandardHelpOptions = true, version = "1.0.0",
    description = "Backend-Driven Drift & Cleanup Inspector for Spring Boot + Vaadin",
    subcommands = {TestGeneratorCLI.class})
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

    @Option(names = {"--navigation"}, description = "Generate navigation analysis")
    boolean navigation;

    @Option(names = {"--openapi-validate"}, description = "Validate OpenAPI spec against contract")
    boolean openApiValidate;

    @Option(names = {"--contract"}, description = "Contract OpenAPI spec file path")
    Path contractSpec;

    @Option(names = {"--generated"}, description = "Generated OpenAPI spec file path")
    Path generatedSpec;

    @Option(names = {"--generate-test"}, description = "Generate test from template (use with --test-type, --class, --package)")
    boolean generateTest;

    @Option(names = {"--test-type"}, description = "Test template type: controller, service, repository, vaadin-view, dto, entity")
    String testType;

    @Option(names = {"--test-class"}, description = "Class name for test generation")
    String testClass;

    @Option(names = {"--test-package"}, description = "Package name for test generation")
    String testPackage;

    @Option(names = {"--test-output"}, description = "Output root directory for generated test")
    Path testOutput;

    @Option(names = {"--secrets-scan"}, description = "Scan for secrets, API keys, passwords, tokens")
    boolean secretsScan;

    @Option(names = {"--cli"}, description = "Run the picocli CLI instead of the MCP stdio server")
    boolean cliMode;

    @Override
    public Integer call() throws Exception {
        // Handle test generation as standalone command
        if (generateTest) {
            System.err.println("Generating test...");
            if (testType == null || testClass == null || testPackage == null) {
                System.err.println("ERROR: --test-type, --test-class, and --test-package are required for test generation");
                System.err.println("Example: --generate-test --test-type controller --test-class UserController --test-package com.example.controller");
                return 1;
            }
            
            TestGeneratorCLI cli = new TestGeneratorCLI();
            cli.templateType = testType;
            cli.className = testClass;
            cli.packageName = testPackage;
            cli.outputRoot = testOutput != null ? testOutput : Paths.get(".");
            
            return cli.call();
        }

        // Handle OpenAPI validation as standalone command (doesn't need backend/vaadin dirs)
        if (openApiValidate) {
            System.err.println("Running OpenAPI validation...");
            if (contractSpec == null || generatedSpec == null) {
                System.err.println("ERROR: Both --contract and --generated must be specified for OpenAPI validation");
                return 1;
            }
            OpenApiValidator validator = new OpenApiValidator();
            OpenApiValidator.ValidationResult result = validator.validate(contractSpec, generatedSpec);
            System.out.println(result.toSummary());
            
            if (result.hasErrors()) {
                System.err.println("OpenAPI validation FAILED with " + result.errorCount() + " errors");
                return 1;
            }
            System.err.println("OpenAPI validation PASSED");
            return 0;
        }

        // Handle secrets scan as standalone command (doesn't need vaadin dirs)
        if (secretsScan) {
            System.err.println("Running secrets scan...");
            SecretsScanner scanner = new SecretsScanner();
            com.backendmcp.platform.TargetProject project = com.backendmcp.platform.TargetProject.discover(backendRoot)
                .orElseThrow(() -> new IllegalStateException("Could not discover project at: " + backendRoot));
            SecretsScanner.ScanResult result = scanner.scan(project);
            System.out.println(result.toSummary());
            
            if (result.hasCritical()) {
                System.err.println("Secrets scan FAILED with " + result.criticalCount() + " critical findings");
                return 1;
            }
            if (result.hasHigh()) {
                System.err.println("Secrets scan WARNING with " + result.highCount() + " high findings");
            }
            System.err.println("Secrets scan PASSED");
            return 0;
        }

        // Standard drift detection requires backend and vaadin directories
        DriftInspectorConfig config = ConfigLoader.load(configFile);

        DriftReport report;
        if (incremental) {
            System.err.println("Running incremental analysis...");
            try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
                report = analyzer.analyzeIncremental(backendRoot, vaadinRoot);
            }
        } else {
            System.err.println("Running full analysis...");
            DriftDetector detector = new DriftDetector(config);
            report = detector.detect(backendRoot, vaadinRoot);
        }

        printReport(report);

        if (capabilityMap) {
            System.err.println("\nGenerating capability map...");
            CapabilityMapAnalyzer capAnalyzer = new CapabilityMapAnalyzer(backendRoot, vaadinRoot);
            CapabilityMapReport capReport = capAnalyzer.analyze(backendRoot, vaadinRoot);
            System.out.println(capAnalyzer.toC4Mermaid(capReport));
        }

        if (securityScan) {
            System.err.println("\nRunning security scan...");
            SecurityIntentAnalyzer secAnalyzer = new SecurityIntentAnalyzer(backendRoot);
            SecurityIntentReport secReport = secAnalyzer.analyze(backendRoot);
            System.err.println("Total findings: " + secReport.getTotalFindings());
            System.err.println("Critical: " + secReport.getCriticalCount() +
                ", High: " + secReport.getHighCount() +
                ", Medium: " + secReport.getMediumCount() +
                ", Low: " + secReport.getLowCount());
        }

        if (navigation) {
            System.err.println("\nGenerating navigation analysis...");
            NavigationAnalyzer navAnalyzer = new NavigationAnalyzer();
            NavigationReport navReport = navAnalyzer.analyze(vaadinRoot);
            System.err.println("Total pages: " + navReport.getTotalPages());
            System.err.println("Pages with navigation: " + navReport.getPagesWithNavigation());
            System.err.println("Pages with professional layout: " + navReport.getPagesWithProfessionalLayout());
            System.err.println("Pages with responsive layout: " + navReport.getPagesWithResponsiveLayout());
            System.err.println("Pages with theming: " + navReport.getPagesWithTheming());
            System.err.println("Total interactive elements: " + navReport.getTotalInteractiveElements());
            System.err.println("Total navigation components: " + navReport.getTotalNavigationComponents());
        }

        return 0;
    }

    private void printReport(DriftReport report) {
        if ("json".equalsIgnoreCase(outputFormat)) {
            printJsonReport(report);
        } else {
            printTextReport(report);
        }
    }

    private void printTextReport(DriftReport report) {
        System.out.println("\n=== Drift Report ===");
        System.out.println("Orphaned Vaadin Bindings: " + report.orphanedVaadinBindings().size());
        System.out.println("Missing UI for Backend Features: " + report.missingUiForBackendFeatures().size());
        System.out.println("Structural Issues: " + report.structuralIssues().size());
        System.out.println("Summary: " + report.summary());
    }

    private void printJsonReport(DriftReport report) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            mapper.enable(SerializationFeature.INDENT_OUTPUT);
            String json = mapper.writeValueAsString(report);
            System.out.println(json);
        } catch (Exception e) {
            System.err.println("Failed to generate JSON report: " + e.getMessage());
            printTextReport(report);
        }
    }

    public static void main(String[] args) {
        // Redirect all console logging to stderr BEFORE Spring Boot starts, so stdout
        // carries ONLY JSON-RPC messages as required by the MCP stdio transport.
        silenceConsoleLogging();

        // Default: launch the Spring AI MCP stdio server. Use --cli to run picocli CLI.
        boolean cliMode = false;
        for (String a : args) {
            if ("--cli".equals(a)) {
                cliMode = true;
                break;
            }
        }
        if (cliMode) {
            int exitCode = new CommandLine(new Main()).execute(args);
            System.exit(exitCode);
        } else {
            SpringApplication application = new SpringApplication(McpServerApplication.class);
            application.setBannerMode(Banner.Mode.OFF);
            application.run(args);
        }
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
