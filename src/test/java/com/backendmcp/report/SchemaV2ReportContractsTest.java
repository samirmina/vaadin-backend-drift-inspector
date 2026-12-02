package com.backendmcp.report;

import com.backendmcp.capability.CapabilityMapReport;
import com.backendmcp.dataflow.DataFlowReport;
import com.backendmcp.model.OpenApiDriftReport;
import com.backendmcp.security.SecurityAuthzDriftReport;
import com.backendmcp.security.SecurityDeepScanReport;
import com.backendmcp.security.SecurityIntentReport;
import com.backendmcp.vaadin.UserFlowReport;
import com.backendmcp.verification.CrossTierVerificationReport;
import com.backendmcp.verification.DeadCodeReport;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.vaadin.VaadinModel;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SchemaV2ReportContractsTest {
    @Test
    void reportsExposeSchemaVersion() {
        assertEquals("2.0", new DataFlowReport(List.of(), List.of()).getSchemaVersion());
        assertEquals("2.0", OpenApiDriftReport.fromDrifts(List.of()).schemaVersion());
        assertEquals("2.0", new SecurityAuthzDriftReport(List.of()).schemaVersion());
        assertEquals("2.0", new SecurityDeepScanReport(List.of()).getSchemaVersion());
        assertEquals("2.0", new SecurityIntentReport(List.of()).getSchemaVersion());
        assertEquals("2.0", new CapabilityMapReport(List.of(), List.of(), List.of()).schemaVersion());
        assertEquals("2.0", new UserFlowReport(List.of(), List.of()).getSchemaVersion());
        assertEquals("2.0", new CrossTierVerificationReport(List.of(), List.of(),
                new BackendModel(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), java.util.Map.of()),
                new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), java.util.Map.of())).schemaVersion());
        assertEquals("2.0", new DeadCodeReport(List.of(), List.of(), List.of(),0,0,0,0,0,0,0,0,0,null).schemaVersion());
        assertEquals("2.0", new com.backendmcp.benchmark.BenchmarkAnalyzer.BenchmarkResult(0L, List.of()).schemaVersion());
        assertEquals("2.0", new com.backendmcp.generator.ControllerGenerator.GenerationResult(true, List.of(), List.of(), List.of()).schemaVersion());
        assertEquals("2.0", new com.backendmcp.generator.EntityGenerator.GenerationResult(true, List.of(), List.of()).schemaVersion());
        assertEquals("2.0", new com.backendmcp.generator.OpenApiGenerator.GenerationResult(true, "out.yaml", 0, List.of()).schemaVersion());
        assertEquals("2.0", new com.backendmcp.config.ConfigValidator.ValidationResult(true, List.of(), List.of(), List.of()).schemaVersion());
    }
}
