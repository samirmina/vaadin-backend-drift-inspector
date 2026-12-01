package com.backendmcp.analysis;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.*;
import com.backendmcp.vaadin.VaadinModel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiDriftAnalyzerConfigTest {

    @Test
    void defaultConfigPreservesDrifts() {
        BackendModel backend = new BackendModel(List.of(
                new com.backendmcp.backend.ControllerEndpoint("C","m","GET","/api/x","void",List.of(),List.of(),List.of(),"S.m")),
                List.of(),List.of(),List.of(),List.of(),List.of(),Map.of());
        OpenApiSpec spec = new OpenApiSpec("3.0.0","t","1","",List.of(),Map.of(),Map.of(),List.of());
        VaadinModel vaadin = new VaadinModel(List.of(),List.of(),List.of(),List.of(),List.of(),Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> baseline = analyzer.analyze(backend, spec, vaadin);
        List<OpenApiDrift> withDefaultConfig = analyzer.analyze(backend, spec, vaadin, new DriftInspectorConfig());
        assertEquals(baseline.size(), withDefaultConfig.size());
        assertFalse(withDefaultConfig.isEmpty());
    }

    @Test
    void precisionConfigCanFilterDrifts() {
        BackendModel backend = new BackendModel(List.of(
                new com.backendmcp.backend.ControllerEndpoint("C","m","GET","/api/x","void",List.of(),List.of(),List.of(),"S.m")),
                List.of(),List.of(),List.of(),List.of(),List.of(),Map.of());
        OpenApiSpec spec = new OpenApiSpec("3.0.0","t","1","",List.of(),Map.of(),Map.of(),List.of());
        VaadinModel vaadin = new VaadinModel(List.of(),List.of(),List.of(),List.of(),List.of(),Map.of());

        DriftInspectorConfig cfg = new DriftInspectorConfig();
        cfg.precision.minSeverity = "CRITICAL";
        List<OpenApiDrift> filtered = new OpenApiDriftAnalyzer().analyze(backend, spec, vaadin, cfg);
        assertTrue(filtered.stream().allMatch(d -> d.severity() == OpenApiDrift.Severity.CRITICAL));
    }
}
