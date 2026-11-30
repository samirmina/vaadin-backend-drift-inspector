package com.backendmcp.report;

import com.backendmcp.dataflow.DataFlowReport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DataFlowReportGoldenFixtureTest {
    private static final ObjectMapper MAPPER = new ObjectMapper().findAndRegisterModules();

    @Test
    void emptyReportMatchesGoldenV2() throws Exception {
        DataFlowReport report = new DataFlowReport(List.of(), List.of());
        JsonNode expected = MAPPER.readTree(Files.readString(Path.of("src/test/resources/golden/dataflow-report-v2-empty.json")));
        JsonNode actual = MAPPER.readTree(MAPPER.writeValueAsString(report));
        assertEquals(expected, actual);
    }
}
