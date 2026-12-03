package com.backendmcp.security;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class SecurityAuthzDriftAnalyzerHardeningTest {

    private ControllerEndpoint endpoint(String path, String pre, String post, List<String> secured, List<String> rolesAllowed,
                                        List<String> methodAnn, List<String> classAnn) {
        return new ControllerEndpoint(
                "c.Ctrl", "m", "GET", path,
                "String", List.of(), List.of(), List.of(), "",
                methodAnn, classAnn, pre, post, secured, rolesAllowed
        );
    }

    private VaadinView view(String route, List<String> roles, boolean anon, boolean permitAll, List<String> secAnn) {
        return new VaadinView(
                "v.View", route,
                List.of(), List.of(), List.of(), List.of(),
                secAnn, roles, anon, permitAll
        );
    }

    @Test
    void excludedPathsAreIgnored() {
        BackendModel backend = new BackendModel(List.of(
                endpoint("/actuator/health", "hasRole('ADMIN')", null, List.of(), List.of(), List.of("PreAuthorize"), List.of()),
                endpoint("/health", "hasRole('ADMIN')", null, List.of(), List.of(), List.of("PreAuthorize"), List.of()),
                endpoint("/metrics/x", "hasRole('ADMIN')", null, List.of(), List.of(), List.of("PreAuthorize"), List.of()),
                endpoint("/info", "hasRole('ADMIN')", null, List.of(), List.of(), List.of("PreAuthorize"), List.of()),
                endpoint("/public/x", "hasRole('ADMIN')", null, List.of(), List.of(), List.of("PreAuthorize"), List.of())
        ), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        VaadinModel vaadin = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(backend, vaadin);
        assertThat(drifts).noneMatch(d -> d.location().contains("/actuator") || d.location().contains("/health")
                || d.location().contains("/metrics") || d.location().contains("/info") || d.location().contains("/public"));
    }

    @Test
    void permitAllMismatchAndAnonymousMismatchDetected() {
        VaadinView anon = view("/a", List.of(), true, false, List.of("AnonymousAllowed"));
        VaadinView permit = view("/b", List.of(), false, true, List.of("PermitAll"));
        ControllerEndpoint secA = endpoint("/a", "hasRole('USER')", null, List.of(), List.of(), List.of("PreAuthorize"), List.of());
        ControllerEndpoint secB = endpoint("/b", null, null, List.of("ROLE_USER"), List.of(), List.of("Secured"), List.of());
        BackendModel backend = new BackendModel(List.of(secA, secB), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        VaadinModel vaadin = new VaadinModel(List.of(anon, permit), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(backend, vaadin);
        assertThat(drifts).anyMatch(d -> "ANONYMOUS_ALLOWED_MISMATCH".equals(d.type()));
        assertThat(drifts).anyMatch(d -> "PERMIT_ALL_MISMATCH".equals(d.type()));
    }

    @Test
    void roleMismatchReportsMissingDirections() {
        ControllerEndpoint ep = endpoint("/admin", "hasAnyRole('ADMIN','MANAGER')", null, List.of(), List.of(), List.of("PreAuthorize"), List.of());
        VaadinView v = view("/admin", List.of("ADMIN", "AUDITOR"), false, false, List.of("RolesAllowed"));
        BackendModel backend = new BackendModel(List.of(ep), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        VaadinModel vaadin = new VaadinModel(List.of(v), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(backend, vaadin);
        SecurityAuthzDrift mismatch = drifts.stream().filter(d -> "ROLE_MISMATCH".equals(d.type())).findFirst().orElseThrow();
        assertThat(mismatch.details().get("missingInVaadin")).contains("MANAGER");
        assertThat(mismatch.details().get("missingInSpring")).contains("AUDITOR");
        assertThat(mismatch.severity()).isEqualTo("HIGH");
    }

    @Test
    void spelUnresolvableCreatesDrift() {
        ControllerEndpoint ep = endpoint("/s", "@unknownBean.check(#missing)", null, List.of(), List.of(), List.of("PreAuthorize"), List.of());
        BackendModel backend = new BackendModel(List.of(ep), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        VaadinModel vaadin = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(backend, vaadin);
        assertThat(drifts).anyMatch(d -> "SPEL_UNRESOLVABLE".equals(d.type()) && d.location().contains("c.Ctrl.m"));
    }

    @Test
    void vaadinRolesWithoutSpringSecurityCounterpartDetected() {
        VaadinView v = view("/admin", List.of("ADMIN"), false, false, List.of("RolesAllowed"));
        ControllerEndpoint ep = endpoint("/admin", null, null, List.of(), List.of(), List.of(), List.of());
        BackendModel backend = new BackendModel(List.of(ep), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        VaadinModel vaadin = new VaadinModel(List.of(v), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(backend, vaadin);
        assertThat(drifts).anyMatch(d -> "PRE_AUTHORIZE_WITHOUT_VAADIN_COUNTERPART".equals(d.type()));
    }

    @Test
    void securedVsRolesAllowedMismatchReportsMissingRoles() {
        ControllerEndpoint ep = endpoint("/admin", null, null, List.of("ROLE_ADMIN", "ROLE_USER"), List.of(), List.of("Secured"), List.of());
        VaadinView v = view("/admin", List.of("ROLE_ADMIN"), false, false, List.of("RolesAllowed"));
        BackendModel backend = new BackendModel(List.of(ep), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        VaadinModel vaadin = new VaadinModel(List.of(v), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = new SecurityAuthzDriftAnalyzer().analyze(backend, vaadin);
        assertThat(drifts).anyMatch(d -> "SECURED_VS_ROLES_ALLOWED_MISMATCH".equals(d.type())
                && (String.join(",", d.evidence()).contains("ROLE_USER") || d.description().contains("ROLE_USER")));
    }
}
