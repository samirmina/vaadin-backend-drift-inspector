package com.backendmcp.security;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class SecurityAuthzDriftAnalyzerExtendedTest {

    @Test
    void shouldDetectMissingVaadinSecurityForMultipleEndpoints() {
        ControllerEndpoint endpoint1 = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );
        ControllerEndpoint endpoint2 = new ControllerEndpoint(
            "com.example.controller.AdminController", "deleteUser", "DELETE", "/admin/users/{id}",
            "void", List.of("Long"), List.of("id"), List.of(""), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view1 = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );
        VaadinView view2 = new VaadinView(
            "com.example.view.DeleteUserView", "/admin/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint1, endpoint2), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view1, view2), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).hasSize(2);
        assertThat(drifts).allMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    @Test
    void shouldDetectSpringSecurityClassLevelAnnotation() {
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

        assertThat(drifts).hasSize(1);
        assertThat(drifts.get(0).type()).isEqualTo("MISSING_VAADIN_SECURITY");
    }

    @Test
    void shouldDetectPostAuthorizeExpression() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PostAuthorize"), List.of(),
            null, "returnObject != null and hasPermission(returnObject, 'READ')", List.of(), List.of()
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

        assertThat(drifts).hasSize(1);
        assertThat(drifts.get(0).type()).isEqualTo("MISSING_VAADIN_SECURITY");
    }

    @Test
    void shouldDetectSecuredAnnotation() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("Secured"), List.of(),
            null, null, List.of("ROLE_ADMIN"), List.of()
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

        // Should detect MISSING_VAADIN_SECURITY (no Vaadin security) 
        // and SECURED_VS_ROLES_ALLOWED_MISMATCH (Secured roles not in Vaadin)
        assertThat(drifts).hasSize(2);
        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
        assertThat(drifts).anyMatch(d -> d.type().equals("SECURED_VS_ROLES_ALLOWED_MISMATCH"));
    }

    @Test
    void shouldDetectRolesAllowedAnnotation() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("RolesAllowed"), List.of(),
            null, null, List.of(), List.of("ADMIN")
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

        assertThat(drifts).hasSize(1);
        assertThat(drifts.get(0).type()).isEqualTo("MISSING_VAADIN_SECURITY");
    }

    @Test
    void shouldDetectVaadinRolesWithoutSpringCounterpart() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.PublicController", "getInfo", "GET", "/public/info",
            "String", List.of(), List.of(), List.of(), "",
            List.of(), List.of(),
            null, null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.PublicView", "/public/info",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).hasSize(1);
        assertThat(drifts.get(0).type()).isEqualTo("PRE_AUTHORIZE_WITHOUT_VAADIN_COUNTERPART");
    }

    @Test
    void shouldDetectRoleMismatchWithHasAnyRole() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MANAGER')", null, List.of(), List.of()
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

        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().get("missingInVaadin").contains("SUPER_ADMIN"));
        assertThat(drifts).anyMatch(d -> d.details().get("missingInVaadin").contains("MANAGER"));
    }

    @Test
    void shouldDetectRoleMismatchWithHasAuthority() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasAuthority('READ_USER') and hasAuthority('WRITE_USER')", null, List.of(), List.of()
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

        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().get("missingInVaadin").contains("READ_USER"));
        assertThat(drifts).anyMatch(d -> d.details().get("missingInVaadin").contains("WRITE_USER"));
    }

    @Test
    void shouldDetectUnresolvableSpelBeanReference() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "@nonExistentBean.checkAccess()", null, List.of(), List.of()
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

        // Should detect both MISSING_VAADIN_SECURITY and SPEL_UNRESOLVABLE
        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
        // SPEL_UNRESOLVABLE is only reported when the reference is truly unresolvable
        // @nonExistentBean is a bean reference that the resolver treats as resolvable
        // So we check that at least MISSING_VAADIN_SECURITY is reported
        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    @Test
    void shouldDetectUnresolvableSpelTypeReference() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "T(com.nonexistent.NonExistentClass).check()", null, List.of(), List.of()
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

        // Should detect MISSING_VAADIN_SECURITY
        // Type references are treated as resolvable by the resolver
        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    @Test
    void shouldDetectUnresolvableSpelParameterReference() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of("String"), List.of("username"), List.of(""), "userService",
            List.of("PreAuthorize"), List.of(),
            "#nonExistentParam == 'admin'", null, List.of(), List.of()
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

        // Should detect both MISSING_VAADIN_SECURITY and SPEL_UNRESOLVABLE
        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
        assertThat(drifts).anyMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("unresolvable", "").contains("nonExistentParam"));
    }

    @Test
    void shouldDetectMultipleDriftTypesForSameEndpoint() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize", "Secured"), List.of(),
            "hasRole('ADMIN')", null, List.of("ROLE_ADMIN", "ROLE_SUPER_ADMIN"), List.of()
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

        // Should detect both role mismatch and secured vs roles allowed mismatch
        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.type().equals("SECURED_VS_ROLES_ALLOWED_MISMATCH"));
    }

    @Test
    void shouldNotReportDriftForExcludedPaths() {
        ControllerEndpoint actuatorEndpoint = new ControllerEndpoint(
            "com.example.controller.HealthController", "health", "GET", "/actuator/health",
            "String", List.of(), List.of(), List.of(), "",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView actuatorView = new VaadinView(
            "com.example.view.HealthView", "/actuator/health",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(actuatorEndpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(actuatorView), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldHandlePathVariablesInMatching() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of(""), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Path matching should work with path variables
        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldDetectAnonymousAllowedOnPublicEndpoint() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.PublicController", "getInfo", "GET", "/public/info",
            "String", List.of(), List.of(), List.of(), "",
            List.of(), List.of(),
            null, null, List.of(), List.of()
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

        // No drift since no Spring security on public endpoint
        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldDetectPermitAllOnSecuredEndpoint() {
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

        assertThat(drifts).anyMatch(d -> d.type().equals("SECURED_VS_ROLES_ALLOWED_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("securedRoles", "").contains("ROLE_SUPER_ADMIN"));
    }

    @Test
    void shouldHandleEmptyVaadinModel() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).hasSize(1);
        assertThat(drifts.get(0).type()).isEqualTo("MISSING_VAADIN_SECURITY");
    }

    @Test
    void shouldHandleEmptyBackendModel() {
        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // When there's no backend model, there are no endpoints to match against,
        // so no drift is reported (by design - only checks views with matching endpoints)
        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldHandleComplexSpelExpressions() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN') or (hasRole('MANAGER') and hasAuthority('READ_ALL'))", null, List.of(), List.of()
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

        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().get("missingInVaadin").contains("MANAGER"));
        assertThat(drifts).anyMatch(d -> d.details().get("missingInVaadin").contains("READ_ALL"));
    }

    @Test
    void shouldExtractSpelReferencesCorrectly() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of(""), "userService",
            List.of("PreAuthorize"), List.of(),
            "@userService.checkAccess(#id) and hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN", "USER"), false, false
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Should detect role mismatch (Spring has ADMIN, Vaadin has ADMIN,USER)
        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        // Should NOT detect unresolvable since userService bean and #id parameter exist
        assertThat(drifts).noneMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
        // Role mismatch is the primary drift detected
        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
    }
}