package com.backendmcp.report;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.verification.CrossTierVerificationReport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CrossTierReportGoldenFixtureTest {
    private static final ObjectMapper MAPPER = new ObjectMapper().findAndRegisterModules();

    @Test
    void emptyReportMatchesGoldenV2() throws Exception {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
                List.of(), List.of(),
                new BackendModel(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()),
                new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()));
        JsonNode expected = MAPPER.readTree(Files.readString(Path.of("src/test/resources/golden/cross-tier-report-v2-empty.json")));
        JsonNode actual = MAPPER.readTree(MAPPER.writeValueAsString(report));
        assertEquals(expected, actual);
    }
}
