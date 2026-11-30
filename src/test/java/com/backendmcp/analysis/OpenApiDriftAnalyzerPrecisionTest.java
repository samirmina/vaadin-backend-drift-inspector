package com.backendmcp.analysis;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.OpenApiDrift;
import com.backendmcp.model.OpenApiEndpoint;
import com.backendmcp.model.OpenApiSpec;
import com.backendmcp.vaadin.VaadinModel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiDriftAnalyzerPrecisionTest {

    @Test
    void minSeverityFiltersLowFindings() {
        BackendModel backend = new BackendModel(
                List.of(new ControllerEndpoint("C", "m", "GET", "/api/x", "void", List.of(), List.of(), List.of(), "S")),
                List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec spec = new OpenApiSpec("3.0.1", "t", "1", "", List.of(), Map.of(), Map.of(), List.of());
        VaadinModel vaadin = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        DriftInspectorConfig config = new DriftInspectorConfig();
        config.precision.minSeverity = "CRITICAL";

        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend, spec, vaadin, config);
        assertTrue(drifts.stream().noneMatch(d -> d.severity() != OpenApiDrift.Severity.CRITICAL));
    }

    @Test
    void nullConfigPreservesBehavior() {
        BackendModel backend = new BackendModel(
                List.of(new ControllerEndpoint("C", "m", "GET", "/api/x", "void", List.of(), List.of(), List.of(), "S")),
                List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec spec = new OpenApiSpec("3.0.1", "t", "1", "", List.of(), Map.of(), Map.of(), List.of());
        VaadinModel vaadin = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<OpenApiDrift> withNull = new OpenApiDriftAnalyzer().analyze(backend, spec, vaadin, null);
        List<OpenApiDrift> def = new OpenApiDriftAnalyzer().analyze(backend, spec, vaadin);
        assertEquals(def.size(), withNull.size());
    }
}
