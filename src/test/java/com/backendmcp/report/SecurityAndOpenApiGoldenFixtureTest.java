package com.backendmcp.report;

import com.backendmcp.model.OpenApiDrift;
import com.backendmcp.model.OpenApiDriftReport;
import com.backendmcp.security.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SecurityAndOpenApiGoldenFixtureTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void securityIntentReportSchemaV2() throws Exception {
        SecurityIntentReport report = new SecurityIntentReport(List.of(
                new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH,
                        "MISSING_AUTH", "C", "m", "desc", "rec",
                        "HIGH", List.of("ev"), Map.of("k", "v"))));
        JsonNode root = MAPPER.readTree(MAPPER.writeValueAsString(report));
        assertEquals("2.0", root.path("schemaVersion").asText());
        assertEquals("HIGH", root.path("findings").get(0).path("confidence").asText());
        assertEquals("MISSING_AUTH", root.path("findings").get(0).path("ruleId").asText());
        assertEquals("2.0", root.path("findings").get(0).path("schemaVersion").asText());
    }

    @Test
    void securityDeepScanReportSchemaV2() throws Exception {
        SecurityDeepScanReport report = new SecurityDeepScanReport(List.of(
                new SecurityFinding(SecurityCategory.DATA_EXPOSURE, SecuritySeverity.CRITICAL,
                        "SECRET", "F", "line 1", "d", "r")));
        JsonNode root = MAPPER.readTree(MAPPER.writeValueAsString(report));
        assertEquals("2.0", root.path("schemaVersion").asText());
        assertEquals("2.0", root.path("findings").get(0).path("schemaVersion").asText());
        assertNotNull(root.path("findings").get(0).path("confidence").asText());
    }

    @Test
    void openApiDriftReportSchemaV2() throws Exception {
        OpenApiDrift drift = new OpenApiDrift(OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI,
                OpenApiDrift.Severity.HIGH, "loc", "desc", "rec", "GET /a", "", "", Map.of(),
                "HIGH", "RULE", List.of("e1"));
        OpenApiDriftReport report = OpenApiDriftReport.fromDrifts(List.of(drift));
        JsonNode root = MAPPER.readTree(MAPPER.writeValueAsString(report));
        assertEquals("2.0", root.path("schemaVersion").asText());
        assertEquals("2.0", root.path("drifts").get(0).path("schemaVersion").asText());
        assertEquals("HIGH", root.path("drifts").get(0).path("confidence").asText());
        assertEquals("RULE", root.path("drifts").get(0).path("ruleId").asText());
    }

    @Test
    void securityIntentGoldenFileMatches() throws Exception {
        SecurityIntentReport report = new SecurityIntentReport(List.of(
                new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH,
                        "MISSING_AUTH", "C", "m", "desc", "rec",
                        "HIGH", List.of("ev"), Map.of("k", "v"))));
        JsonNode actual = MAPPER.readTree(MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(report));
        JsonNode expected = MAPPER.readTree(Files.readString(Path.of("src/test/resources/golden/security-intent-report-v2.json")));
        assertEquals(expected, actual);
    }

    @Test
    void openApiDriftGoldenFileMatches() throws Exception {
        OpenApiDrift drift = new OpenApiDrift(OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI,
                OpenApiDrift.Severity.HIGH, "loc", "desc", "rec", "GET /a", "", "", Map.of(),
                "HIGH", "RULE", List.of("e1"));
        OpenApiDriftReport report = OpenApiDriftReport.fromDrifts(List.of(drift));
        JsonNode actual = MAPPER.readTree(MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(report));
        JsonNode expected = MAPPER.readTree(Files.readString(Path.of("src/test/resources/golden/openapi-drift-report-v2.json")));
        assertEquals(expected, actual);
    }
}
