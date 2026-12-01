package com.backendmcp.security;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SecurityAuthzDriftAnalyzerConfigTest {

    @Test
    void defaultConfigPreservesBehavior() {
        BackendModel backend = new BackendModel(List.of(
                new ControllerEndpoint("C","m","GET","/api/x","void",List.of(),List.of(),List.of(),"S.m",
                        List.of("@PreAuthorize(\"hasRole('ADMIN')\")"), List.of(), "hasRole('ADMIN')", null, List.of(), List.of())),
                List.of(),List.of(),List.of(),List.of(),List.of(),Map.of());
        VaadinModel vaadin = new VaadinModel(List.of(
                new VaadinView("V","/x",List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),false,false)),
                List.of(),List.of(),List.of(),List.of(),Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> baseline = analyzer.analyze(backend, vaadin);
        List<SecurityAuthzDrift> withDefault = analyzer.analyze(backend, vaadin, new DriftInspectorConfig());
        assertEquals(baseline.size(), withDefault.size());
    }

    @Test
    void precisionConfigFiltersByMinSeverity() {
        BackendModel backend = new BackendModel(List.of(
                new ControllerEndpoint("C","m","GET","/api/x","void",List.of(),List.of(),List.of(),"S.m",
                        List.of("@PreAuthorize(\"hasRole('ADMIN')\")"), List.of(), "hasRole('ADMIN')", null, List.of(), List.of())),
                List.of(),List.of(),List.of(),List.of(),List.of(),Map.of());
        VaadinModel vaadin = new VaadinModel(List.of(
                new VaadinView("V","/x",List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),false,false)),
                List.of(),List.of(),List.of(),List.of(),Map.of());

        DriftInspectorConfig cfg = new DriftInspectorConfig();
        cfg.precision.minSeverity = "CRITICAL";
        List<SecurityAuthzDrift> filtered = new SecurityAuthzDriftAnalyzer().analyze(backend, vaadin, cfg);
        assertTrue(filtered.stream().allMatch(d -> "CRITICAL".equals(d.severity())));
    }
}
