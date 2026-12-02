package com.backendmcp.verification;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.vaadin.VaadinModel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CrossTierVerifierConfigTest {

    @Test
    void defaultConfigPreservesBehavior() {
        BackendModel backend = new BackendModel(List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),Map.of());
        VaadinModel vaadin = new VaadinModel(List.of(),List.of(),List.of(),List.of(),List.of(),Map.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backend, vaadin);
        CrossTierVerificationReport baseline = verifier.verify();
        CrossTierVerificationReport withDefault = verifier.verify(new DriftInspectorConfig());
        assertEquals(baseline.issues().size(), withDefault.issues().size());
        assertEquals(baseline.mappings().size(), withDefault.mappings().size());
    }

    @Test
    void precisionConfigFiltersIssues() {
        BackendModel backend = new BackendModel(List.of(
                new com.backendmcp.backend.ControllerEndpoint("C","m","GET","/api/users","void",List.of(),List.of(),List.of(),"S.m")),
                List.of(),List.of(),List.of(),List.of(),List.of(),Map.of());
        VaadinModel vaadin = new VaadinModel(List.of(),List.of(),List.of(),List.of(),List.of(),Map.of());
        DriftInspectorConfig cfg = new DriftInspectorConfig();
        cfg.precision.minSeverity = "CRITICAL";
        CrossTierVerificationReport filtered = new CrossTierVerifier(backend, vaadin).verify(cfg);
        assertTrue(filtered.issues().stream().allMatch(i -> i.severity() == VerificationIssue.Severity.CRITICAL));
    }
}
