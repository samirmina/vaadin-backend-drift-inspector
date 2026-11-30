package com.backendmcp.security;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SecurityAuthzDriftAnalyzerPrecisionTest {

    @Test
    void minSeverityFiltersDrifts() {
        BackendModel backend = new BackendModel(
                List.of(new ControllerEndpoint("C","m","GET","/x","void",List.of(),List.of(),List.of(),"S")),
                List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        VaadinModel vaadin = new VaadinModel(
                List.of(new VaadinView("V","/x",List.of(),List.of(),List.of(),List.of(),List.of(),List.of("ADMIN"),false,false)),
                List.of(), List.of(), List.of(), List.of(), Map.of());

        DriftInspectorConfig config = new DriftInspectorConfig();
        config.precision.minSeverity = "CRITICAL";
        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(backend, vaadin, config);
        assertTrue(drifts.stream().allMatch(d -> "CRITICAL".equals(d.severity())));
    }

    @Test
    void nullConfigPreservesBehavior() {
        BackendModel backend = new BackendModel(
                List.of(new ControllerEndpoint("C","m","GET","/x","void",List.of(),List.of(),List.of(),"S")),
                List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        VaadinModel vaadin = new VaadinModel(
                List.of(new VaadinView("V","/x",List.of(),List.of(),List.of(),List.of(),List.of(),List.of("ADMIN"),false,false)),
                List.of(), List.of(), List.of(), List.of(), Map.of());
        assertEquals(new SecurityAuthzDriftAnalyzer().analyze(backend, vaadin).size(),
                new SecurityAuthzDriftAnalyzer().analyze(backend, vaadin, null).size());
    }
}
