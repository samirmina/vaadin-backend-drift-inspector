package com.backendmcp.security;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

class SecurityAuthzDriftAnalyzerTest {

    @Test
    void shouldDetectVaadinRolesWithoutSpringSecurity() {
        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of(), List.of(), null, null, List.of(), List.of()
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isNotEmpty();
        assertThat(drifts).anyMatch(d -> d.type().equals("PRE_AUTHORIZE_WITHOUT_VAADIN_COUNTERPART"));
        assertThat(drifts).anyMatch(d -> d.severity().equals("HIGH"));
    }

    @Test
    void shouldDetectSpringSecurityWithoutVaadinSecurity() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isNotEmpty();
        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    @Test
    void shouldDetectRoleMismatch() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isNotEmpty();
        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().get("missingInVaadin").contains("ADMIN"));
    }

    @Test
    void shouldDetectAnonymousAllowedMismatch() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.PublicController", "getInfo", "GET", "/public/info",
            "String", List.of(), List.of(), List.of(), "",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.PublicView", "/public/info",
            List.of(), List.of(), List.of(), List.of(),
            List.of("AnonymousAllowed"), List.of(), true, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isNotEmpty();
        assertThat(drifts).anyMatch(d -> d.type().equals("ANONYMOUS_ALLOWED_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.severity().equals("HIGH"));
    }

    @Test
    void shouldDetectPermitAllMismatch() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("PermitAll"), List.of(), false, true
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isNotEmpty();
        assertThat(drifts).anyMatch(d -> d.type().equals("PERMIT_ALL_MISMATCH"));
    }

    @Test
    void shouldDetectSecuredVsRolesAllowedMismatch() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("Secured"), List.of(),
            null, null, List.of("ROLE_ADMIN", "ROLE_SUPER_ADMIN"), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isNotEmpty();
        assertThat(drifts).anyMatch(d -> d.type().equals("SECURED_VS_ROLES_ALLOWED_MISMATCH"));
    }

    @Test
    void shouldExtractRolesFromSpel() {
        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        
        // Test hasRole and hasAnyRole through the public API
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN') and hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);
        
        // Should detect role mismatch - Spring has ADMIN,USER but Vaadin has only ADMIN
        assertThat(drifts).isNotEmpty();
        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().get("missingInVaadin").contains("USER"));
    }

    @Test
    void shouldNotReportDriftWhenAligned() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Should have no ROLE_MISMATCH drifts since roles align
        assertThat(drifts).noneMatch(d -> d.type().equals("ROLE_MISMATCH"));
    }

    @Test
    void shouldExcludeActuatorPaths() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.HealthController", "health", "GET", "/actuator/health",
            "String", List.of(), List.of(), List.of(), "",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.HealthView", "/actuator/health",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Actuator paths should be excluded
        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldHandleHasAnyRoleInSpel() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasAnyRole('ADMIN', 'SUPER_ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Should detect SUPER_ADMIN missing in Vaadin
        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().get("missingInVaadin").contains("SUPER_ADMIN"));
    }

    @Test
    void shouldHandleClassLevelSecurityAnnotations() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of(), List.of("PreAuthorize"),
            null, null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Should detect class-level PreAuthorize as Spring security
        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }
}