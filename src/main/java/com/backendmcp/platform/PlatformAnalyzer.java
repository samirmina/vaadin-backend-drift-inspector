package com.backendmcp.platform;

import com.backendmcp.analysis.OpenApiAnalyzer;
import com.backendmcp.analysis.OpenApiDriftAnalyzer;
import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.dataflow.DataFlowAnalyzer;
import com.backendmcp.dataflow.DataFlowReport;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.model.DriftReport;
import com.backendmcp.model.OpenApiDrift;
import com.backendmcp.model.OpenApiSpec;
import com.backendmcp.report.JsonReportGenerator;
import com.backendmcp.security.SecurityAuthzDriftAnalyzer;
import com.backendmcp.security.SecurityAuthzDriftReport;
import com.backendmcp.security.SecurityIntentAnalyzer;
import com.backendmcp.security.SecurityIntentReport;
import com.backendmcp.vaadin.NavigationAnalyzer;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.vaadin.UserFlowAnalyzer;
import com.backendmcp.vaadin.UserFlowReport;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class PlatformAnalyzer {

    private final TargetProject backendProject;
    private final Optional<TargetProject> vaadinProject;
    private final Optional<Path> openApiSpec;
    private final Duration timeout;
    private final Map<String, Object> analysisCache;
    private final DriftInspectorConfig config;

    private PlatformAnalyzer(Builder builder) {
        this.backendProject = builder.backendProject;
        this.vaadinProject = builder.vaadinProject;
        this.openApiSpec = builder.openApiSpec;
        this.timeout = builder.timeout;
        this.analysisCache = new ConcurrentHashMap<>();
        this.config = builder.config == null ? new DriftInspectorConfig() : builder.config;
    }

    public static Builder forBackend(Path backendRoot) {
        return new Builder().backendRoot(backendRoot);
    }

    public PlatformAnalysisResult analyze() {
        Instant start = Instant.now();
        Map<String, Object> results = new ConcurrentHashMap<>();

        // Phase 1: Build backend
        BuildResult backendBuild = backendProject.builder(timeout).compile();
        results.put("backendBuild", backendBuild);
        if (!backendBuild.success()) {
            return PlatformAnalysisResult.failure("Backend build failed", results, Duration.between(start, Instant.now()));
        }

        // Phase 2: Run backend tests
        BuildResult backendTest = backendProject.builder(timeout).test();
        results.put("backendTest", backendTest);

        // Phase 3: Build Vaadin if present
        vaadinProject.ifPresent(vp -> {
            BuildResult vaadinBuild = vp.builder(timeout).compile();
            results.put("vaadinBuild", vaadinBuild);
            if (vaadinBuild.success()) {
                BuildResult vaadinTest = vp.builder(timeout).test();
                results.put("vaadinTest", vaadinTest);
            }
        });

        // Phase 4: Run analyzers on built artifacts
        runAnalyzers(results);

        // Phase 5: Collect coverage if available
        collectCoverage(results);

        return PlatformAnalysisResult.success(results, Duration.between(start, Instant.now()));
    }

    private void runAnalyzers(Map<String, Object> results) {
        Path backendRoot = backendProject.root();
        Path vaadinRoot = vaadinProject.map(TargetProject::root).orElse(null);

        // Backend analysis
        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendRoot);
        BackendModel backendModel = backendAnalyzer.analyze(backendRoot);
        results.put("backendModel", backendModel);
        results.put("backendAnalysis", backendModel);

        // Vaadin analysis
        vaadinProject.ifPresent(vp -> {
            VaadinAnalyzer vaadinAnalyzer = new VaadinAnalyzer();
            VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinRoot);
            results.put("vaadinModel", vaadinModel);
            results.put("vaadinAnalysis", vaadinModel);

            NavigationAnalyzer navAnalyzer = new NavigationAnalyzer();
            NavigationReport navReport = navAnalyzer.analyze(vaadinRoot);
            results.put("navigationAnalysis", navReport);

            UserFlowAnalyzer flowAnalyzer = new UserFlowAnalyzer();
            UserFlowReport flowReport = flowAnalyzer.analyze(vaadinRoot);
            results.put("userFlowAnalysis", flowReport);
        });

        // Security analysis
        SecurityIntentAnalyzer securityAnalyzer = new SecurityIntentAnalyzer(backendRoot);
        SecurityIntentReport securityReport = securityAnalyzer.analyze(backendRoot, config);
        results.put("securityAnalysis", securityReport);

        // Dataflow analysis
        if (vaadinRoot != null) {
            DataFlowAnalyzer dataflowAnalyzer = new DataFlowAnalyzer(backendRoot, vaadinRoot, config);
            DataFlowReport dataflowReport = dataflowAnalyzer.analyze(backendRoot, vaadinRoot);
            results.put("dataflowAnalysis", dataflowReport);
        }

        // Drift analysis
        if (vaadinRoot != null) {
            DriftDetector driftDetector = new DriftDetector(config);
            DriftReport driftReport = driftDetector.detect(backendRoot, vaadinRoot);
            analysisCache.put("driftReport", driftReport);
            results.put("driftAnalysis", driftReport);
        }

        // OpenAPI analysis
        openApiSpec.ifPresent(spec -> {
            OpenApiAnalyzer openApiAnalyzer = new OpenApiAnalyzer();
            OpenApiSpec openApiSpecModel = openApiAnalyzer.analyze(spec);
            results.put("openApiAnalysis", openApiSpecModel);

            OpenApiDriftAnalyzer openApiDriftAnalyzer = new OpenApiDriftAnalyzer();
            // OpenApiDriftAnalyzer.analyze takes (BackendModel, OpenApiSpec, VaadinModel)
            vaadinProject.ifPresent(vp -> {
                VaadinAnalyzer va = new VaadinAnalyzer();
                VaadinModel vm = va.analyze(vp.root());
                List<OpenApiDrift> openApiDrifts = openApiDriftAnalyzer.analyze(backendModel, openApiSpecModel, vm, config);
                results.put("openApiDriftAnalysis", openApiDrifts);
            });
        });
    }

    private void collectCoverage(Map<String, Object> results) {
        Path backendRoot = backendProject.root();
        Path jacocoExec = backendRoot.resolve("target/jacoco.exec");
        if (Files.exists(jacocoExec)) {
            results.put("jacocoExec", jacocoExec.toString());
        }

        Path jacocoXml = backendRoot.resolve("target/site/jacoco/jacoco.xml");
        if (Files.exists(jacocoXml)) {
            results.put("jacocoReport", jacocoXml.toString());
        }

        vaadinProject.ifPresent(vp -> {
            Path vaadinJacoco = vp.root().resolve("target/jacoco.exec");
            if (Files.exists(vaadinJacoco)) {
                results.put("vaadinJacocoExec", vaadinJacoco.toString());
            }
        });
    }

    public String generateJsonReport() throws IOException {
        JsonReportGenerator generator = new JsonReportGenerator();
        
        // Get drift report from analysis cache or run drift detection
        DriftReport driftReport = null;
        if (analysisCache.containsKey("driftReport")) {
            driftReport = (DriftReport) analysisCache.get("driftReport");
        } else if (vaadinProject.isPresent()) {
            DriftDetector driftDetector = new DriftDetector(new DriftInspectorConfig());
            driftReport = driftDetector.detect(backendProject.root(), vaadinProject.get().root());
        }
        
        if (driftReport != null) {
            Path tempFile = Files.createTempFile("drift-report-", ".json");
            generator.generate(driftReport, tempFile);
            return Files.readString(tempFile);
        }
        return "{}";
    }

    public static class Builder {
        private TargetProject backendProject;
        private Optional<TargetProject> vaadinProject = Optional.empty();
        private Optional<Path> openApiSpec = Optional.empty();
        private Duration timeout = Duration.ofMinutes(10);
        private DriftInspectorConfig config = new DriftInspectorConfig();

        public Builder backendRoot(Path root) {
            TargetProject.discover(root).ifPresent(this::backendProject);
            return this;
        }

        public Builder vaadinRoot(Path root) {
            TargetProject.discover(root).ifPresent(p -> this.vaadinProject = Optional.of(p));
            return this;
        }

        public Builder openApiSpec(Path spec) {
            this.openApiSpec = Optional.of(spec);
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }

        public Builder config(DriftInspectorConfig config) {
            this.config = config == null ? new DriftInspectorConfig() : config;
            return this;
        }

        public PlatformAnalyzer build() {
            if (backendProject == null) {
                throw new IllegalStateException("Backend project required");
            }
            return new PlatformAnalyzer(this);
        }

        private void backendProject(TargetProject tp) {
            this.backendProject = tp;
        }
    }
}