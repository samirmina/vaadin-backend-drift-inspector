package com.backendmcp.report;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.capability.CapabilityMapReport;
import com.backendmcp.dataflow.DataFlowReport;
import com.backendmcp.performance.PerformanceProfile;
import com.backendmcp.pipeline.PipelineAnalysisResult;
import com.backendmcp.platform.BuildResult;
import com.backendmcp.platform.PlatformAnalysisResult;
import com.backendmcp.ui.UITestResult;
import com.backendmcp.ui.VaadinUITestResult;
import com.backendmcp.verification.DeadCodeReport;
import com.backendmcp.model.*;
import com.backendmcp.security.SecurityAuthzDriftReport;
import com.backendmcp.security.SecurityDeepScanReport;
import com.backendmcp.security.SecurityIntentReport;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.vaadin.UserFlowReport;
import com.backendmcp.vaadin.VaadinAccessibilityReport;
import com.backendmcp.vaadin.VaadinLayoutFixResult;
import com.backendmcp.vaadin.VaadinLayoutReport;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinStyleReport;
import com.backendmcp.verification.CrossTierVerificationReport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class McpReportContractsSmokeTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void keyReportsExposeSchemaV2() throws Exception {
        Object[] reports = new Object[] {
                new DriftReport(List.of(), List.of(), List.of(), List.of(), new SecurityAuthzDriftReport(List.of()),
                        List.of(), OpenApiDriftReport.fromDrifts(List.of()), new Summary(0,0,0,0,0,0,0,0,0,0,0,0,"2026-01-01T00:00:00Z")),
                OpenApiDriftReport.fromDrifts(List.of()),
                new DataFlowReport(List.of(), List.of()),
                new CrossTierVerificationReport(List.of(), List.of(), new BackendModel(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), java.util.Map.of()),
                        new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), java.util.Map.of())),
                new SecurityIntentReport(List.of()),
                new SecurityDeepScanReport(List.of()),
                new NavigationReport(List.of()),
                new VaadinLayoutReport(List.of(), 0, 0, 0, 0, 0, 0),
                new VaadinStyleReport(List.of(), 0, 0, 0, 0, 0, 0),
                new VaadinAccessibilityReport(List.of(), 0, 0, 0, 0, 0, 0),
                new UserFlowReport(List.of(), List.of()),
                new CapabilityMapReport(List.of(), List.of(), List.of()),
                new VaadinUITestResult(0, 0, List.of(), "http://localhost:8080")
        };
        for (Object report : reports) {
            JsonNode node = MAPPER.readTree(MAPPER.writeValueAsString(report));
            assertEquals("2.0", node.path("schemaVersion").asText(), report.getClass().getName() + " schemaVersion");
        }
    }

    @Test
    void keyReportsProvideSummary() throws Exception {
        Object[] reports = new Object[] {
                new DriftReport(List.of(), List.of(), List.of(), List.of(), new SecurityAuthzDriftReport(List.of()),
                        List.of(), OpenApiDriftReport.fromDrifts(List.of()), new Summary(0,0,0,0,0,0,0,0,0,0,0,0,"2026-01-01T00:00:00Z")),
                new DataFlowReport(List.of(), List.of()),
                new CrossTierVerificationReport(List.of(), List.of(), new BackendModel(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), java.util.Map.of()),
                        new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), java.util.Map.of())),
                new SecurityIntentReport(List.of()),
                new SecurityDeepScanReport(List.of()),
                new VaadinLayoutReport(List.of(), 0, 0, 0, 0, 0, 0),
                new VaadinStyleReport(List.of(), 0, 0, 0, 0, 0, 0),
                new VaadinAccessibilityReport(List.of(), 0, 0, 0, 0, 0, 0),
                OpenApiDriftReport.fromDrifts(List.of()),
                new SecurityAuthzDriftReport(List.of()),
                OpenApiDriftReport.fromDrifts(List.of()),
                new SecurityAuthzDriftReport(List.of()),
                new UserFlowReport(List.of(), List.of()),
                new PerformanceProfile(List.of(), 0, 0, 0, 0, 0, 0, 0),
                new PipelineAnalysisResult(List.of(), List.of(), 0, 0, 0, 0, 0, java.util.Map.of(), java.util.Map.of()),
                BuildResult.failure(java.nio.file.Path.of("."), com.backendmcp.platform.BuildSystem.MAVEN, "err", java.time.Duration.ZERO),
                PlatformAnalysisResult.failure("err", java.time.Duration.ZERO),
                new DeadCodeReport(List.of(), List.of(), List.of(), 0, 0, 0, 0, 0, 0, 0, 0, 0, null),
                UITestResult.passed("t","d",1),
                new VaadinLayoutFixResult(List.of(), 0, 0, 0, 0, 0, 0),
                new VaadinUITestResult(0, 0, List.of(), "http://localhost:8080")
        };
        for (Object report : reports) {
            String summary = (String) report.getClass().getMethod("toSummary").invoke(report);
            assertNotNull(summary, report.getClass().getName());
            assertFalse(summary.isBlank(), report.getClass().getName());
        }
    }
}
