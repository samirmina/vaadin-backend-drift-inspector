package com.backendmcp.mcp.resources;

import com.backendmcp.analysis.OpenApiAnalyzer;
import com.backendmcp.analysis.OpenApiValidator;
import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.capability.CapabilityMapAnalyzer;
import com.backendmcp.capability.CapabilityMapReport;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.crossmodule.CrossModuleDependencyAnalyzer;
import com.backendmcp.dataflow.DataFlowAnalyzer;
import com.backendmcp.dataflow.DataFlowReport;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.model.DriftReport;
import com.backendmcp.platform.TargetProject;
import com.backendmcp.security.SecurityIntentAnalyzer;
import com.backendmcp.security.SecurityIntentReport;
import com.backendmcp.vaadin.NavigationAnalyzer;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.vaadin.UserFlowAnalyzer;
import com.backendmcp.vaadin.UserFlowReport;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Registers MCP {@code resources/*} capabilities so clients can discover and read
 * backend-mcp data via {@code resource://} URIs, similar to Google Workspace MCP's
 * spreadsheet/doc resources and GitHub MCP's repository resources.
 * <p>
 * Each resource template exposes a URI pattern (e.g. {@code drift://report/{backendRoot}/{vaadinRoot}})
 * backed by a content provider function that runs the corresponding analyzer and
 * returns the result as text.
 */
@Configuration
public class ResourcesConfig {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Registered resource templates: URI pattern -> content provider. */
    @Bean
    public Map<String, ResourceTemplate> resourceTemplates() {
        Map<String, ResourceTemplate> templates = new LinkedHashMap<>();

        templates.put("drift://report/{backendRoot}/{vaadinRoot}",
                new ResourceTemplate("drift://report/{backendRoot}/{vaadinRoot}",
                        "Drift analysis report between a Spring Boot backend and Vaadin frontend.",
                        args -> {
                            Path backend = Paths.get((String) args.get("backendRoot"));
                            Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
                            DriftReport report = new DriftDetector(config).detect(backend, vaadin);
                            return driftReportText(report);
                        }));

        templates.put("drift://report/incremental/{backendRoot}/{vaadinRoot}",
                new ResourceTemplate("drift://report/incremental/{backendRoot}/{vaadinRoot}",
                        "Incremental drift analysis report with MapDB caching.",
                        args -> {
                            Path backend = Paths.get((String) args.get("backendRoot"));
                            Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
                            try (com.backendmcp.incremental.IncrementalAnalyzer analyzer =
                                     new com.backendmcp.incremental.IncrementalAnalyzer(
                                             Paths.get(".drift-cache"), config)) {
                                DriftReport report = analyzer.analyzeIncremental(backend, vaadin);
                                return driftReportText(report);
                            }
                        }));

        templates.put("security://findings/{backendRoot}",
                new ResourceTemplate("security://findings/{backendRoot}",
                        "Security intent analysis findings for a Spring Boot backend.",
                        args -> {
                            Path backend = Paths.get((String) args.get("backendRoot"));
                            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
                            SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(backend);
                            SecurityIntentReport report = analyzer.analyze(backend, config);
                            return securityReportText(report);
                        }));

        templates.put("openapi://spec/{backendRoot}",
                new ResourceTemplate("openapi://spec/{backendRoot}",
                        "OpenAPI / Swagger specification extracted from a Spring Boot backend.",
                        args -> {
                            Path backend = Paths.get((String) args.get("backendRoot"));
                            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
                            OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
                            com.backendmcp.model.OpenApiSpec spec = analyzer.analyze(backend, backend, config);
                            return openApiSpecText(spec);
                        }));

        templates.put("openapi://drift/{backendRoot}/{vaadinRoot}",
                new ResourceTemplate("openapi://drift/{backendRoot}/{vaadinRoot}",
                        "OpenAPI drift analysis comparing Spring Boot controllers, OpenAPI spec, and Vaadin views.",
                        args -> {
                            Path backend = Paths.get((String) args.get("backendRoot"));
                            Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
                            BackendAnalyzer ba = new BackendAnalyzer(backend);
                            BackendModel backendModel = ba.analyze(backend, config);
                            com.backendmcp.model.OpenApiSpec openApiSpec =
                                    new OpenApiAnalyzer().analyze(backend, backend, config);
                            VaadinModel vaadinModel = new VaadinAnalyzer().analyze(vaadin, config);
                            java.util.List<com.backendmcp.model.OpenApiDrift> drifts =
                                    new com.backendmcp.analysis.OpenApiDriftAnalyzer()
                                            .analyze(backendModel, openApiSpec, vaadinModel, config);
                            com.backendmcp.model.OpenApiDriftReport report =
                                    com.backendmcp.model.OpenApiDriftReport.fromDrifts(drifts);
                            return openApiDriftReportText(report);
                        }));

        templates.put("navigation://report/{vaadinRoot}",
                new ResourceTemplate("navigation://report/{vaadinRoot}",
                        "Vaadin navigation, layout, theming, and interactive elements report.",
                        args -> {
                            Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
                            NavigationAnalyzer analyzer = new NavigationAnalyzer();
                            NavigationReport report = analyzer.analyze(vaadin, config);
                            return navigationReportText(report);
                        }));

        templates.put("user-flow://graph/{vaadinRoot}",
                new ResourceTemplate("user-flow://graph/{vaadinRoot}",
                        "Vaadin user navigation flow graph as Mermaid flowchart.",
                        args -> {
                            Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml")); UserFlowReport report = new UserFlowAnalyzer().analyze(vaadin, config);
                            return report.toMermaid();
                        }));

        templates.put("capability://map/{backendRoot}/{vaadinRoot}",
                new ResourceTemplate("capability://map/{backendRoot}/{vaadinRoot}",
                        "C4 capability map (Mermaid) showing backend capabilities and Vaadin views.",
                        args -> {
                            Path backend = Paths.get((String) args.get("backendRoot"));
                            Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
                            CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(backend, vaadin);
                            CapabilityMapReport report = analyzer.analyze(backend, vaadin, config);
                            return analyzer.toC4Mermaid(report);
                        }));

        templates.put("dataflow://report/{backendRoot}/{vaadinRoot}",
                new ResourceTemplate("dataflow://report/{backendRoot}/{vaadinRoot}",
                        "Data flow analysis report (N+1, @Transactional, taint tracking, lazy loading).",
                        args -> {
                            Path backend = Paths.get((String) args.get("backendRoot"));
                            Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
                            DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backend, vaadin, config);
                            DataFlowReport report = analyzer.analyze(backend, vaadin);
                            return dataflowReportText(report);
                        }));

        // ===================================================================
        // Multi-Module Project Pattern Resource Templates
        // ===================================================================

        templates.put("project://structure/{projectRoot}",
                new ResourceTemplate("project://structure/{projectRoot}",
                        "Multi-module project structure analysis: discovers all modules, build systems, and dependencies.",
                        args -> {
                            Path projectRoot = Paths.get((String) args.get("projectRoot"));
                            Optional<TargetProject> project = TargetProject.discover(projectRoot);
                            if (project.isEmpty()) {
                                return "No recognized project structure found at: " + projectRoot;
                            }
                            StringBuilder sb = new StringBuilder();
                            sb.append("=== Project Structure ===\n");
                            sb.append("Root: ").append(project.get().root()).append("\n");
                            sb.append("Name: ").append(project.get().name()).append("\n");
                            sb.append("Build System: ").append(project.get().buildSystem()).append("\n");
                            sb.append("Version: ").append(project.get().version()).append("\n");
                            sb.append("Modules: ").append(project.get().modules().size()).append("\n");
                            for (String mod : project.get().modules()) {
                                sb.append("  - ").append(mod).append("\n");
                            }
                            sb.append("\n=== All Projects (including nested) ===\n");
                            List<TargetProject> allProjects = project.get().allProjects();
                            sb.append("Total: ").append(allProjects.size()).append("\n");
                            for (TargetProject p : allProjects) {
                                sb.append("  ").append(p.name()).append(" (").append(p.buildSystem()).append(") -> ").append(p.root()).append("\n");
                            }
                            return sb.toString();
                        }));

        templates.put("drift://module-report/{projectRoot}/{backendModule}/{vaadinModule}",
                new ResourceTemplate("drift://module-report/{projectRoot}/{backendModule}/{vaadinModule}",
                        "Drift analysis between a specific backend module and Vaadin module in a multi-module project.",
                        args -> {
                            Path projectRoot = Paths.get((String) args.get("projectRoot"));
                            String backendModule = (String) args.get("backendModule");
                            String vaadinModule = (String) args.get("vaadinModule");
                            
                            Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                            if (targetProject.isEmpty()) {
                                return "No recognized project at: " + projectRoot;
                            }
                            
                            Optional<TargetProject> backendMod = targetProject.get().subModule(backendModule);
                            Optional<TargetProject> vaadinMod = targetProject.get().subModule(vaadinModule);
                            
                            if (backendMod.isEmpty()) {
                                return "Backend module not found: " + backendModule;
                            }
                            if (vaadinMod.isEmpty()) {
                                return "Vaadin module not found: " + vaadinModule;
                            }
                            
                            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
                            DriftReport report = new DriftDetector(config).detect(backendMod.get().root(), vaadinMod.get().root());
                            return driftReportText(report);
                        }));

        templates.put("capability://module-map/{projectRoot}",
                new ResourceTemplate("capability://module-map/{projectRoot}",
                        "Per-module capability maps with aggregated cross-module view for multi-module projects.",
                        args -> {
                            Path projectRoot = Paths.get((String) args.get("projectRoot"));
                            Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                            if (targetProject.isEmpty()) {
                                return "No recognized project at: " + projectRoot;
                            }
                            
                            CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(projectRoot, projectRoot);
                            CapabilityMapAnalyzer.ModuleCapabilityMapReport report = analyzer.analyzeMultiModule(targetProject.get());
                            
                            StringBuilder sb = new StringBuilder();
                            sb.append("=== Module Capability Maps ===\n\n");
                            for (Map.Entry<String, CapabilityMapReport> entry : report.moduleReports().entrySet()) {
                                sb.append("--- Module: ").append(entry.getKey()).append(" ---\n");
                                sb.append(entry.getValue().components().size()).append(" components, ");
                                sb.append(entry.getValue().relationships().size()).append(" relationships\n\n");
                            }
                            sb.append("--- Aggregated View ---\n");
                            sb.append(report.aggregatedReport().components().size()).append(" total components, ");
                            sb.append(report.aggregatedReport().relationships().size()).append(" total relationships\n\n");
                            
                            CrossModuleDependencyAnalyzer.CrossModuleDependencyReport crossModule = report.crossModuleReport();
                            sb.append("--- Cross-Module Dependencies ---\n");
                            crossModule.interModuleGraph().moduleDependencies().forEach((mod, deps) -> {
                                if (!deps.isEmpty()) {
                                    sb.append(mod).append(" -> ").append(deps).append("\n");
                                }
                            });
                            return sb.toString();
                        }));

        templates.put("dependency://cross-module/{projectRoot}",
                new ResourceTemplate("dependency://cross-module/{projectRoot}",
                        "Cross-module dependency graph with coupling metrics (Ca, Ce, I) and cycle detection.",
                        args -> {
                            Path projectRoot = Paths.get((String) args.get("projectRoot"));
                            Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                            if (targetProject.isEmpty()) {
                                return "No recognized project at: " + projectRoot;
                            }
                            
                            CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(projectRoot);
                            CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report = analyzer.analyze(targetProject.get());
                            
                            StringBuilder sb = new StringBuilder();
                            sb.append("=== Cross-Module Dependency Analysis ===\n\n");
                            
                            sb.append("--- Module Dependencies ---\n");
                            report.interModuleGraph().moduleDependencies().forEach((mod, deps) -> {
                                if (!deps.isEmpty()) {
                                    sb.append(mod).append(" depends on: ").append(deps).append("\n");
                                } else {
                                    sb.append(mod).append(" (no dependencies)\n");
                                }
                            });
                            
                            sb.append("\n--- Module Dependents (reverse) ---\n");
                            report.interModuleGraph().moduleDependents().forEach((mod, deps) -> {
                                if (!deps.isEmpty()) {
                                    sb.append(mod).append(" used by: ").append(deps).append("\n");
                                }
                            });
                            
                            sb.append("\n--- Module Metrics ---\n");
                            report.metrics().afferentCoupling().forEach((mod, ca) -> {
                                int ce = report.metrics().efferentCoupling().getOrDefault(mod, 0);
                                double i = report.metrics().instability().getOrDefault(mod, 0.0);
                                sb.append(mod).append(": Ca=").append(ca).append(", Ce=").append(ce).append(", I=").append(String.format("%.2f", i)).append("\n");
                            });
                            
                            if (!report.moduleCycles().isEmpty()) {
                                sb.append("\n--- Module Cycles ---\n");
                                report.moduleCycles().forEach((mod, cycle) -> {
                                    sb.append("Cycle at ").append(mod).append(": ").append(cycle).append("\n");
                                });
                            }
                            
                            return sb.toString();
                        }));

        // ===================================================================
        // Project Pattern Templates (Spring Boot + Vaadin, Microservices, etc.)
        // ===================================================================

        templates.put("pattern://spring-boot-vaadin/{projectRoot}",
                new ResourceTemplate("pattern://spring-boot-vaadin/{projectRoot}",
                        "Analyze a Spring Boot + Vaadin multi-module project structure and provide best-practice guidance.",
                        args -> {
                            Path projectRoot = Paths.get((String) args.get("projectRoot"));
                            Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                            if (targetProject.isEmpty()) {
                                return "No recognized project at: " + projectRoot;
                            }
                            
                            TargetProject project = targetProject.get();
                            StringBuilder sb = new StringBuilder();
                            sb.append("=== Spring Boot + Vaadin Pattern Analysis ===\n\n");
                            sb.append("Project: ").append(project.name()).append("\n");
                            sb.append("Build System: ").append(project.buildSystem()).append("\n");
                            sb.append("Modules: ").append(project.allProjects().size()).append("\n\n");
                            
                            sb.append("--- Recommended Structure ---\n");
                            sb.append("parent/                 # Parent POM (packaging=pom)\n");
                            sb.append("  backend/              # Spring Boot backend module\n");
                            sb.append("    src/main/java/...   # Controllers, Services, Entities\n");
                            sb.append("  frontend/             # Vaadin frontend module\n");
                            sb.append("    src/main/java/...   # Views, Components, Layouts\n");
                            sb.append("  shared/               # Shared DTOs, enums, constants\n\n");
                            
                            sb.append("--- Detected Modules ---\n");
                            for (TargetProject mod : project.allProjects()) {
                                sb.append("  ").append(mod.name()).append(": ").append(mod.buildSystem()).append("\n");
                            }
                            
                            sb.append("\n--- Cross-Module Drift Check ---\n");
                            sb.append("Run: drift://module-report/{projectRoot}/backend/frontend\n");
                            sb.append("Run: capability://module-map/{projectRoot}\n");
                            sb.append("Run: dependency://cross-module/{projectRoot}\n");
                            
                            return sb.toString();
                        }));

        templates.put("pattern://microservices/{projectRoot}",
                new ResourceTemplate("pattern://microservices/{projectRoot}",
                        "Analyze a microservices architecture project structure.",
                        args -> {
                            Path projectRoot = Paths.get((String) args.get("projectRoot"));
                            Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                            if (targetProject.isEmpty()) {
                                return "No recognized project at: " + projectRoot;
                            }
                            
                            TargetProject project = targetProject.get();
                            StringBuilder sb = new StringBuilder();
                            sb.append("=== Microservices Pattern Analysis ===\n\n");
                            sb.append("Project: ").append(project.name()).append("\n");
                            sb.append("Total Modules: ").append(project.allProjects().size()).append("\n\n");
                            
                            sb.append("--- Recommended Structure ---\n");
                            sb.append("gateway/                # API Gateway (Spring Cloud Gateway)\n");
                            sb.append("service-a/              # Microservice A\n");
                            sb.append("service-b/              # Microservice B\n");
                            sb.append("shared/                 # Shared libraries (DTOs, events)\n");
                            sb.append("config/                 # Spring Cloud Config\n\n");
                            
                            sb.append("--- Detected Services ---\n");
                            for (TargetProject mod : project.allProjects()) {
                                sb.append("  ").append(mod.name()).append(": ").append(mod.root()).append("\n");
                            }
                            
                            sb.append("\n--- Cross-Service Dependencies ---\n");
                            sb.append("Run: dependency://cross-module/{projectRoot}\n");
                            
                            return sb.toString();
                        }));

        templates.put("pattern://modular-monolith/{projectRoot}",
                new ResourceTemplate("pattern://modular-monolith/{projectRoot}",
                        "Analyze a modular monolith project structure with clear module boundaries.",
                        args -> {
                            Path projectRoot = Paths.get((String) args.get("projectRoot"));
                            Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                            if (targetProject.isEmpty()) {
                                return "No recognized project at: " + projectRoot;
                            }
                            
                            TargetProject project = targetProject.get();
                            StringBuilder sb = new StringBuilder();
                            sb.append("=== Modular Monolith Pattern Analysis ===\n\n");
                            sb.append("Project: ").append(project.name()).append("\n");
                            sb.append("Total Modules: ").append(project.allProjects().size()).append("\n\n");
                            
                            sb.append("--- Recommended Structure ---\n");
                            sb.append("core/                   # Core domain (shared kernel)\n");
                            sb.append("module-order/           # Order bounded context\n");
                            sb.append("module-payment/         # Payment bounded context\n");
                            sb.append("module-inventory/       # Inventory bounded context\n");
                            sb.append("web/                    # Web entry point (controllers)\n\n");
                            
                            sb.append("--- Detected Modules ---\n");
                            for (TargetProject mod : project.allProjects()) {
                                sb.append("  ").append(mod.name()).append(": ").append(mod.root()).append("\n");
                            }
                            
                            sb.append("\n--- Module Boundaries Verification ---\n");
                            sb.append("Run: dependency://cross-module/{projectRoot}\n");
                            sb.append("Run: analyze_cross_module_dependencies (MCP tool)\n");
                            
                            return sb.toString();
                        }));

        return templates;
    }

    /* --------------------------------------------------------------- */
    /* Report text helpers                                             */
    /* --------------------------------------------------------------- */

    private static String driftReportText(DriftReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Drift Report ===\n");
        sb.append("Orphaned Vaadin Bindings: ").append(report.orphanedVaadinBindings().size()).append("\n");
        sb.append("Missing UI for Backend Features: ").append(report.missingUiForBackendFeatures().size()).append("\n");
        sb.append("Structural Issues: ").append(report.structuralIssues().size()).append("\n");
        sb.append("Summary: ").append(report.summary()).append("\n");
        return sb.toString();
    }

    private static String securityReportText(SecurityIntentReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Security Scan Report ===\n");
        sb.append("Total findings: ").append(report.getTotalFindings()).append("\n");
        sb.append("Critical: ").append(report.getCriticalCount()).append("\n");
        sb.append("High: ").append(report.getHighCount()).append("\n");
        sb.append("Medium: ").append(report.getMediumCount()).append("\n");
        sb.append("Low: ").append(report.getLowCount()).append("\n");
        return sb.toString();
    }

    private static String openApiSpecText(com.backendmcp.model.OpenApiSpec spec) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== OpenAPI Specification ===\n");
        sb.append("Version: ").append(spec.openApiVersion()).append("\n");
        sb.append("Title: ").append(spec.infoTitle()).append("\n");
        sb.append("Info Version: ").append(spec.infoVersion()).append("\n");
        sb.append("Total Endpoints: ").append(spec.endpoints().size()).append("\n");
        sb.append("Total Schemas: ").append(spec.schemas().size()).append("\n");
        for (var ep : spec.endpoints()) {
            sb.append("  ").append(ep.httpMethod()).append(" ").append(ep.path()).append("\n");
        }
        return sb.toString();
    }

    private static String openApiDriftReportText(com.backendmcp.model.OpenApiDriftReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== OpenAPI Drift Analysis Report ===\n");
        sb.append("Total drifts: ").append(report.totalDrifts()).append("\n");
        sb.append("Critical: ").append(report.criticalCount()).append("\n");
        sb.append("High: ").append(report.highCount()).append("\n");
        sb.append("Medium: ").append(report.mediumCount()).append("\n");
        sb.append("Low: ").append(report.lowCount()).append("\n");
        return sb.toString();
    }

    private static String navigationReportText(NavigationReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Navigation Analysis Report ===\n");
        sb.append("Total pages: ").append(report.getTotalPages()).append("\n");
        sb.append("Pages with navigation: ").append(report.getPagesWithNavigation()).append("\n");
        sb.append("Pages with professional layout: ").append(report.getPagesWithProfessionalLayout()).append("\n");
        sb.append("Pages with responsive layout: ").append(report.getPagesWithResponsiveLayout()).append("\n");
        sb.append("Pages with theming: ").append(report.getPagesWithTheming()).append("\n");
        sb.append("Total interactive elements: ").append(report.getTotalInteractiveElements()).append("\n");
        sb.append("Total navigation components: ").append(report.getTotalNavigationComponents()).append("\n");
        return sb.toString();
    }

    private static String dataflowReportText(DataFlowReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Data Flow Analysis Report ===\n");
        sb.append("Schema Version: ").append(report.getSchemaVersion()).append("\n");
        sb.append("Total traces: ").append(report.getTotalTraces()).append("\n");
        sb.append("Total issues: ").append(report.getTotalIssues()).append("\n");
        sb.append("Critical: ").append(report.getCriticalCount()).append("\n");
        sb.append("High: ").append(report.getHighCount()).append("\n");
        sb.append("Medium: ").append(report.getMediumCount()).append("\n");
        sb.append("Low: ").append(report.getLowCount()).append("\n");
        report.getIssuesByType().forEach((t, c) -> sb.append("  ").append(t).append(": ").append(c).append("\n"));
        return sb.toString();
    }

    /* --------------------------------------------------------------- */
    /* Resource template definition                                    */
    /* --------------------------------------------------------------- */

    public record ResourceTemplate(String uriTemplate, String description,
                                   Function<Map<String, Object>, String> contentProvider) {
    }
}
