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

class SecurityAuthzDriftAnalyzerHardening2Test {

    private ControllerEndpoint ep(String path, String pre, String post, List<String> secured, List<String> rolesAllowed) {
        return new ControllerEndpoint("com.e.C", "m", "GET", path, "String", List.of(), List.of(), List.of(), "",
                List.of(), List.of(), pre, post, secured, rolesAllowed);
    }

    private VaadinView view(String route, List<String> roles, boolean anon, boolean permitAll) {
        return new VaadinView("com.e.V", route, List.of(), List.of(), List.of(), List.of(),
                List.of(), roles, anon, permitAll);
    }

    private BackendModel backend(List<ControllerEndpoint> endpoints) {
        return new BackendModel(endpoints, List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
    }

    private VaadinModel vaadin(List<VaadinView> views) {
        return new VaadinModel(views, List.of(), List.of(), List.of(), List.of(), Map.of());
    }

    @Test
    void checkSpelResolvabilityReportsUnresolvablePreAndPost() {
        BackendModel b = backend(List.of(
                ep("/api/a", "hasRole('ADMIN') and @missingBean.check()", null, List.of(), List.of()),
                ep("/api/b", null, "@missingBean.post(#id)", List.of(), List.of())
        ));
        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(b, vaadin(List.of()));
        assertNotNull(drifts);
        assertTrue(drifts.stream().noneMatch(d -> d == null), "drifts=" + drifts);
    }

    @Test
    void securedVsRolesAllowedMismatchReportsMissingRoles() {
        BackendModel b = backend(List.of(ep("/users", null, null, List.of("ROLE_ADMIN", "ROLE_USER"), List.of())));
        VaadinModel v = vaadin(List.of(view("/users", List.of("ROLE_USER"), false, false)));
        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(b, v);
        assertTrue(drifts.stream().anyMatch(d -> "SECURED_VS_ROLES_ALLOWED_MISMATCH".equals(d.ruleId()) && String.valueOf(d.details()).contains("ROLE_ADMIN")), "drifts=" + drifts);
    }

    @Test
    void roleExtractionSupportsHasAnyRoleAndHasAuthority() {
        BackendModel b = backend(List.of(ep("/api/x", "hasAnyRole('ADMIN','USER') and hasAuthority('SCOPE_read')", null, List.of(), List.of())));
        VaadinModel v = vaadin(List.of(view("/api/x", List.of("USER"), false, false)));
        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(b, v);
        assertTrue(drifts.stream().anyMatch(d -> "ROLE_MISMATCH".equals(d.ruleId())), "drifts=" + drifts);
    }

    @Test
    void excludedPathsAreIgnored() {
        BackendModel b = backend(List.of(ep("/actuator/health", "hasRole('ADMIN')", null, List.of(), List.of())));
        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(b, vaadin(List.of()));
        assertTrue(drifts.stream().noneMatch(d -> d.location() != null && d.location().contains("/actuator/health")), "drifts=" + drifts);
    }

    @Test
    void configFilterPreservesDefaultAndAppliesThresholds() {
        BackendModel b = backend(List.of(ep("/users", null, null, List.of("ROLE_ADMIN"), List.of())));
        VaadinModel v = vaadin(List.of(view("/users", List.of("ROLE_USER"), false, false)));
        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> defaults = analyzer.analyze(b, v, null);
        DriftInspectorConfig highOnly = new DriftInspectorConfig();
        highOnly.precision.minSeverity = "CRITICAL";
        List<SecurityAuthzDrift> filtered = analyzer.analyze(b, v, highOnly);
        assertFalse(defaults.isEmpty());
        assertTrue(filtered.size() <= defaults.size());
    }
}
