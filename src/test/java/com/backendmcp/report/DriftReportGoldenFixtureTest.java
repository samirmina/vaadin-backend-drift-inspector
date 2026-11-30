package com.backendmcp.report;

import com.backendmcp.model.*;
import com.backendmcp.security.SecurityAuthzDrift;
import com.backendmcp.security.SecurityAuthzDriftReport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DriftReportGoldenFixtureTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void emptyReportMatchesGoldenV2() throws Exception {
        DriftReport report = new DriftReport(
                List.of(), List.of(), List.of(), List.of(),
                new SecurityAuthzDriftReport(List.of()),
                List.of(), OpenApiDriftReport.fromDrifts(List.of()),
                new Summary(0,0,0,0,0,0,0,0,0,0,0,0,"2026-01-01T00:00:00Z"));
        JsonNode actual = MAPPER.readTree(MAPPER.writeValueAsString(report));
        JsonNode expected = MAPPER.readTree(Files.readString(Path.of("src/test/resources/golden/drift-report-v2-empty.json")));
        assertEquals(expected, actual);
        assertEquals("2.0", actual.path("schemaVersion").asText());
    }

    @Test
    void findingFieldsAreSerialized() throws Exception {
        MissingUiFeature f = new MissingUiFeature("C","m","GET /x","T","HIGH","MEDIUM","RULE_X",
                List.of("e1"), java.util.Map.of("k","v"));
        DriftReport report = new DriftReport(List.of(), List.of(f), List.of(), List.of(),
                new SecurityAuthzDriftReport(List.of()), List.of(), OpenApiDriftReport.fromDrifts(List.of()),
                new Summary(0,1,0,0,0,0,0,0,0,0,0,0,"2026-01-01T00:00:00Z"));
        JsonNode n = MAPPER.readTree(MAPPER.writeValueAsString(report)).path("missingUiForBackendFeatures").get(0);
        assertEquals("HIGH", n.path("severity").asText());
        assertEquals("MEDIUM", n.path("confidence").asText());
        assertEquals("RULE_X", n.path("ruleId").asText());
        assertEquals("e1", n.path("evidence").get(0).asText());
        assertEquals("v", n.path("metadata").path("k").asText());
    }

    @Test
    void reportWithFindingsSerializesSchemaV2Fields() throws Exception {
        OrphanedBinding ob = new OrphanedBinding("V.b","BINDER","f","HIGH","HIGH","ORPHANED_BINDING",
                List.of("view=V"), java.util.Map.of("viewClass","V"));
        StructuralIssue si = new StructuralIssue(StructuralIssueType.EMPTY_GRID,"V","d","MEDIUM","HIGH",
                "EMPTY_GRID", List.of("grid=g"), java.util.Map.of("viewClass","V"));
        DriftReport report = new DriftReport(List.of(ob), List.of(), List.of(si), List.of(),
                new SecurityAuthzDriftReport(List.of()), List.of(), OpenApiDriftReport.fromDrifts(List.of()),
                new Summary(1,0,1,0,0,0,0,0,0,0,0,0,"2026-01-01T00:00:00Z"));
        JsonNode root = MAPPER.readTree(MAPPER.writeValueAsString(report));
        assertEquals("2.0", root.path("schemaVersion").asText());
        JsonNode b = root.path("orphanedVaadinBindings").get(0);
        assertEquals("HIGH", b.path("confidence").asText());
        assertEquals("ORPHANED_BINDING", b.path("ruleId").asText());
        assertEquals("view=V", b.path("evidence").get(0).asText());
        JsonNode s = root.path("structuralIssues").get(0);
        assertEquals("EMPTY_GRID", s.path("ruleId").asText());
        assertEquals("HIGH", s.path("confidence").asText());
    }

    @Test
    void driftReportHasSchemaV2AndPrecisionDefaults() throws Exception {
        DriftReport report = new DriftReport(List.of(), List.of(), List.of(), List.of(), null, List.of(), null,
                new Summary(0,0,0,0,0,0,0,0,0,0,0,0,java.time.Instant.parse("2026-01-01T00:00:00Z").toString()));
        assertEquals("2.0", report.schemaVersion());
        String json = MAPPER.writeValueAsString(report);
        assertTrue(json.contains("\"schemaVersion\":\"2.0\"") || json.contains("\"schemaVersion\" : \"2.0\""));
    }

    @Test
    void openApiDriftSerializesSchemaV2Fields() throws Exception {
        OpenApiDrift drift = new OpenApiDrift(
                OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI, OpenApiDrift.Severity.HIGH,
                "GET /api/x", "desc", "rec", "GET /api/x", null, null, java.util.Map.of(),
                "HIGH", "OPENAPI_CONTROLLER_NOT_IN_SPEC", List.of("controller=GET /api/x"));
        JsonNode node = MAPPER.readTree(MAPPER.writeValueAsString(drift));
        assertEquals("HIGH", node.path("confidence").asText());
        assertEquals("OPENAPI_CONTROLLER_NOT_IN_SPEC", node.path("ruleId").asText());
        assertEquals("controller=GET /api/x", node.path("evidence").get(0).asText());
    }

    @Test
    void securityFindingSerializesSchemaV2Fields() throws Exception {
        com.backendmcp.security.SecurityFinding finding = new com.backendmcp.security.SecurityFinding(
                com.backendmcp.security.SecurityCategory.SQL_INJECTION,
                com.backendmcp.security.SecuritySeverity.HIGH,
                "SEC-001", "C", "m", "desc", "rec",
                "HIGH", List.of("evidence=1"), java.util.Map.of("k","v"));
        JsonNode node = MAPPER.readTree(MAPPER.writeValueAsString(finding));
        assertEquals("HIGH", node.path("confidence").asText());
        assertEquals("SEC-001", node.path("ruleId").asText());
        assertEquals("evidence=1", node.path("evidence").get(0).asText());
        assertEquals("v", node.path("metadata").path("k").asText());
    }

    @Test
    void populatedReportMatchesGoldenV2() throws Exception {
        DriftReport report = new DriftReport(
                List.of(new OrphanedBinding("com.example.OrderView", "BINDER", "missing", "WARNING", "HIGH", "ORPHANED_BINDING",
                        List.of("view=com.example.OrderView", "missingField=missing"), java.util.Map.of("beanType", "Order"))),
                List.of(new MissingUiFeature("OrderController", "create", "POST /api/orders", "OrderDto", "HIGH", "MEDIUM", "MISSING_UI_FEATURE",
                        List.of("endpoint=POST /api/orders"), java.util.Map.of("httpMethod", "POST"))),
                List.of(new StructuralIssue(StructuralIssueType.EMPTY_GRID, "OrderView", "Grid g has no columns", "MEDIUM", "HIGH", "EMPTY_GRID",
                        List.of("grid=g"), java.util.Map.of("viewClass", "OrderView"))),
                List.of(new SecurityAuthzDrift("ROLE_MISMATCH", "HIGH", "GET /api/orders", "Role mismatch", "Align roles",
                        "hasRole('ADMIN')", "@RolesAllowed(\"USER\")", java.util.Map.of(), "HIGH", "ROLE_MISMATCH", List.of("spring=hasRole('ADMIN')"))),
                new SecurityAuthzDriftReport(List.of(new SecurityAuthzDrift("ROLE_MISMATCH", "HIGH", "GET /api/orders", "Role mismatch", "Align roles",
                        "hasRole('ADMIN')", "@RolesAllowed(\"USER\")", java.util.Map.of(), "HIGH", "ROLE_MISMATCH", List.of("spring=hasRole('ADMIN')")))),
                List.of(new OpenApiDrift(OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI, OpenApiDrift.Severity.HIGH,
                        "GET /api/orders", "missing", "add", "GET /api/orders", null, null, java.util.Map.of(), "HIGH", "OPENAPI_CONTROLLER_NOT_IN_SPEC",
                        List.of("controller=GET /api/orders"))),
                OpenApiDriftReport.fromDrifts(List.of(new OpenApiDrift(OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI, OpenApiDrift.Severity.HIGH,
                        "GET /api/orders", "missing", "add", "GET /api/orders", null, null, java.util.Map.of(), "HIGH", "OPENAPI_CONTROLLER_NOT_IN_SPEC",
                        List.of("controller=GET /api/orders")))),
                new Summary(1,1,1,1,1,1,0,0,0,0,1,0, java.time.Instant.parse("2026-01-01T00:00:00Z").toString()));
        JsonNode actual = MAPPER.readTree(MAPPER.writeValueAsString(report));
        JsonNode expected = MAPPER.readTree(Files.readString(Path.of("src/test/resources/golden/drift-report-v2-populated.json")));
        assertEquals(expected, actual);
    }
}
