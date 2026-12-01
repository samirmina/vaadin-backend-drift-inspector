package com.backendmcp.report;

import com.backendmcp.performance.PerformanceProfile;
import com.backendmcp.pipeline.PipelineAnalysisResult;
import com.backendmcp.platform.BuildResult;
import com.backendmcp.platform.BuildSystem;
import com.backendmcp.platform.PlatformAnalysisResult;
import com.backendmcp.ui.UITestResult;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.vaadin.UserFlowReport;
import com.backendmcp.vaadin.VaadinAccessibilityReport;
import com.backendmcp.vaadin.VaadinLayoutFixResult;
import com.backendmcp.vaadin.VaadinLayoutReport;
import com.backendmcp.vaadin.VaadinStyleReport;
import com.backendmcp.security.SecurityAuthzDriftReport;
import com.backendmcp.security.SecurityDeepScanReport;
import com.backendmcp.security.SecurityIntentReport;
import com.backendmcp.capability.CapabilityMapReport;
import com.backendmcp.model.DriftReport;
import com.backendmcp.model.OpenApiDriftReport;
import com.backendmcp.dataflow.DataFlowReport;
import com.backendmcp.ui.VaadinUITestResult;
import com.backendmcp.verification.CrossTierVerificationReport;
import com.backendmcp.verification.DeadCodeReport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class McpReportGoldenFixturesTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Path GOLDEN = Path.of("src/test/resources/golden");

    private void assertGolden(String file, Object report) throws Exception {
        MAPPER.findAndRegisterModules();
        JsonNode actual = MAPPER.readTree(MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(report));
        JsonNode expected = MAPPER.readTree(Files.readString(GOLDEN.resolve(file)));
        normalize(actual);
        normalize(expected);
        assertEquals(expected, actual, file);
    }

    private void normalize(JsonNode node) {
        if (node == null) return;
        if (node.isObject()) {
            if (node.has("projectRoot")) {
                ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("projectRoot", "<PROJECT_ROOT>");
            }
            node.fields().forEachRemaining(e -> normalize(e.getValue()));
        } else if (node.isArray()) {
            node.forEach(this::normalize);
        }
    }

    @Test void userFlow() throws Exception { assertGolden("user-flow-report-v2.json", new UserFlowReport(List.of(), List.of())); }
    @Test void navigation() throws Exception { assertGolden("navigation-report-v2.json", new NavigationReport(List.of())); }
    @Test void performanceProfile() throws Exception { assertGolden("performance-profile-v2.json", new PerformanceProfile(List.of(),0,0,0,0,0,0,0)); }
    @Test void buildResult() throws Exception { assertGolden("build-result-v2.json", BuildResult.failure(Path.of("."), BuildSystem.MAVEN, "err", Duration.ZERO)); }
    @Test void platformAnalysis() throws Exception { assertGolden("platform-analysis-result-v2.json", PlatformAnalysisResult.failure("err", Duration.ZERO)); }
    @Test void deadCode() throws Exception { assertGolden("dead-code-report-v2.json", new DeadCodeReport(List.of(),List.of(),List.of(),0,0,0,0,0,0,0,0,0,null)); }
    @Test void pipeline() throws Exception { assertGolden("pipeline-analysis-result-v2.json", new PipelineAnalysisResult(List.of(),List.of(),0,0,0,0,0,Map.of(),Map.of())); }
    @Test void uiTest() throws Exception { assertGolden("ui-test-result-v2.json", UITestResult.passed("t","d",1)); }
    @Test void layoutFix() throws Exception { assertGolden("vaadin-layout-fix-result-v2.json", new VaadinLayoutFixResult(List.of(),0,0,0,0,0,0)); }
    @Test void layoutReport() throws Exception { assertGolden("vaadin-layout-report-v2.json", new VaadinLayoutReport(List.of(),0,0,0,0,0,0)); }
    @Test void styleReport() throws Exception { assertGolden("vaadin-style-report-v2.json", new VaadinStyleReport(List.of(),0,0,0,0,0,0)); }
    @Test void accessibilityReport() throws Exception { assertGolden("vaadin-accessibility-report-v2.json", new VaadinAccessibilityReport(List.of(),0,0,0,0,0,0)); }
    @Test void crossTierReport() throws Exception { assertGolden("cross-tier-verification-report-v2.json", new CrossTierVerificationReport(List.of(), List.of(), new com.backendmcp.backend.BackendModel(List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),Map.of()), new com.backendmcp.vaadin.VaadinModel(List.of(),List.of(),List.of(),List.of(),List.of(),Map.of()))); }
    @Test void securityAuthzDriftReport() throws Exception { assertGolden("security-authz-drift-report-v2.json", new SecurityAuthzDriftReport(List.of())); }
    @Test void capabilityMapReport() throws Exception { assertGolden("capability-map-report-v2.json", new CapabilityMapReport(List.of(),List.of(),List.of())); }
    @Test void securityDeepScanReport() throws Exception { assertGolden("security-deep-scan-report-v2.json", new SecurityDeepScanReport(List.of())); }
    @Test void dataFlowReport() throws Exception { assertGolden("data-flow-report-v2.json", new DataFlowReport(List.of(),List.of())); }
    @Test void driftReport() throws Exception { assertGolden("drift-report-v2.json", new DriftReport(List.of(),List.of(),List.of(),List.of(),null,List.of(),null,null)); }
    @Test void openApiDriftReport() throws Exception { assertGolden("open-api-drift-report-v2.json", new OpenApiDriftReport(List.of(),0,0,0,0,0,0,Map.of())); }
    @Test void vaadinUiTestResult() throws Exception { assertGolden("vaadin-ui-test-result-v2.json", new VaadinUITestResult(0,0,List.of(),"http://localhost:8080")); }
    @Test void securityIntentReport() throws Exception { assertGolden("security-intent-report-v2.json", new SecurityIntentReport(List.of(new com.backendmcp.security.SecurityFinding(com.backendmcp.security.SecurityCategory.AUTHORIZATION, com.backendmcp.security.SecuritySeverity.HIGH, "MISSING_AUTH", "C", "m", "desc", "rec", "HIGH", List.of("ev"), Map.of("k","v"))))); }
}
