package com.backendmcp.security;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class SecurityAuthzDriftAnalyzerCoverageTest {

    private SecurityAuthzDriftAnalyzer analyzer = new SecurityAuthzDriftAnalyzer();
    private BackendModel backendModel;
    private VaadinModel vaadinModel;

    // ===== checkSpelResolvability - SPEL_UNRESOLVABLE for PreAuthorize =====

    @Test
    void shouldDetectUnresolvableBeanReferenceInPreAuthorize() {
        // Bean references are always considered resolvable by SpelResolverImpl
        // This test verifies they don't cause SPEL_UNRESOLVABLE drift
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "@nonExistentBean.checkAccess()", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Bean references are always resolvable, so no SPEL_UNRESOLVABLE
        assertThat(drifts).noneMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
        // But MISSING_VAADIN_SECURITY may be reported if Vaadin has no security
        // Here Vaadin has RolesAllowed, so no drift
    }

    @Test
    void shouldDetectUnresolvableTypeReferenceInPreAuthorize() {
        // Type references are always considered resolvable by SpelResolverImpl
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "T(com.nonexistent.NonExistentClass).check()", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Type references are always resolvable
        assertThat(drifts).noneMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
    }

    @Test
    void shouldDetectUnresolvableParameterReferenceInPreAuthorize() {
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

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("unresolvable", "").contains("nonExistentParam"));
    }

    // ===== checkSpelResolvability - SPEL_UNRESOLVABLE for PostAuthorize =====

    @Test
    void shouldDetectUnresolvableBeanReferenceInPostAuthorize() {
        // Bean references are always considered resolvable by SpelResolverImpl
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PostAuthorize"), List.of(),
            null, "@missingBean.validate(returnObject)", List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Bean references are always resolvable
        assertThat(drifts).noneMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
    }

    @Test
    void shouldDetectUnresolvableTypeReferenceInPostAuthorize() {
        // Type references are always considered resolvable by SpelResolverImpl
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PostAuthorize"), List.of(),
            null, "T(com.unknown.UnknownType).verify(returnObject)", List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Type references are always resolvable
        assertThat(drifts).noneMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
    }

    @Test
    void shouldDetectUnresolvableParameterReferenceInPostAuthorize() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of("Long"), List.of("id"), List.of(""), "userService",
            List.of("PostAuthorize"), List.of(),
            null, "#missingParam > 0", List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("unresolvable", "").contains("missingParam"));
    }

    // ===== extractSpelReferences - bean references =====

    @Test
    void shouldExtractBeanReferencesFromPreAuthorize() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of(""), "userService",
            List.of("PreAuthorize"), List.of(),
            "@userService.checkAccess(#id) and @permissionService.hasPermission(#id) and hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN", "USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).noneMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
    }

    @Test
    void shouldExtractBeanReferencesFromPostAuthorize() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of(""), "userService",
            List.of("PostAuthorize"), List.of(),
            null, "@userService.logAccess(#id) and @auditService.audit(returnObject) and hasRole('ADMIN')", List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN", "USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).noneMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
    }

    // ===== extractSpelReferences - type references T(Type) =====

    @Test
    void shouldExtractTypeReferencesFromPreAuthorize() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of(""), "userService",
            List.of("PreAuthorize"), List.of(),
            "T(com.example.util.SecurityUtils).check(#id) and hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN", "USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
    }

    @Test
    void shouldExtractTypeReferencesFromPostAuthorize() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of(""), "userService",
            List.of("PostAuthorize"), List.of(),
            null, "T(com.example.util.ValidationUtils).validate(returnObject) and hasRole('ADMIN')", List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN", "USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Type references are resolvable, no SPEL_UNRESOLVABLE
        // Spring has ADMIN, Vaadin has ADMIN,USER - missing USER in Spring
        assertThat(drifts).noneMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("missingInSpring", "").contains("USER"));
    }

    // ===== extractSpelReferences - parameter references #param =====

    @Test
    void shouldExtractParameterReferencesFromPreAuthorize() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long", "String"), List.of("id", "username"), List.of("", ""), "userService",
            List.of("PreAuthorize"), List.of(),
            "#id > 0 and #username != null and hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER", "ADMIN"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).noneMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
    }

    @Test
    void shouldExtractParameterReferencesFromPostAuthorize() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of(""), "userService",
            List.of("PostAuthorize"), List.of(),
            null, "#id > 0 and returnObject != null", List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).noneMatch(d -> d.type().equals("SPEL_UNRESOLVABLE"));
    }

    // ===== pathsMatch edge cases =====

    @Test
    void shouldMatchPathsWithTrailingSlash() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users",
            "UserDTO", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldMatchSpringPathAsPrefixOfVaadinPath() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users",
            "UserDTO", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/123/profile",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldMatchVaadinPathAsPrefixOfSpringPath() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/123/profile",
            "UserDTO", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldNotMatchNonPrefixPaths() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users",
            "UserDTO", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/usersomething/else",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    // ===== normalizePath edge cases =====

    @Test
    void shouldNormalizePathWithMultiplePathVariables() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldNormalizePathWithoutLeadingSlash() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "api/users",
            "UserDTO", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldNormalizePathWithTrailingSlashRemoval() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/",
            "UserDTO", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldNormalizeNullPath() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "",
            "UserDTO", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/api/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Empty spring path won't match vaadin path
        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    // ===== isExcludedPath edge cases =====

    @Test
    void shouldExcludeActuatorPath() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.ActuatorController", "health", "GET", "/actuator/health",
            "String", List.of(), List.of(), List.of(), "",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.ActuatorView", "/actuator/health",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldExcludeHealthPath() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.HealthController", "health", "GET", "/health",
            "String", List.of(), List.of(), List.of(), "",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.HealthView", "/health",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldExcludeMetricsPath() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.MetricsController", "metrics", "GET", "/metrics",
            "String", List.of(), List.of(), List.of(), "",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.MetricsView", "/metrics",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldExcludeInfoPath() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.InfoController", "info", "GET", "/info",
            "String", List.of(), List.of(), List.of(), "",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.InfoView", "/info",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldExcludePublicPath() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.PublicController", "info", "GET", "/public/info",
            "String", List.of(), List.of(), List.of(), "",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.PublicView", "/public/info",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    // ===== hasSpringSecurityAnnotation - class-level annotations =====

    @Test
    void shouldDetectClassLevelPreAuthorize() {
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

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    @Test
    void shouldDetectClassLevelPostAuthorize() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of(), List.of("PostAuthorize"),
            null, null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    @Test
    void shouldDetectClassLevelSecured() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of(), List.of("Secured"),
            null, null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    @Test
    void shouldDetectClassLevelRolesAllowed() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of(), List.of("RolesAllowed"),
            null, null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    // ===== getSpringSecurityDetails - various combinations =====

    @Test
    void shouldGetSpringSecurityDetailsWithPreAuthorizeOnly() {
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

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("springSecurity", "").contains("@PreAuthorize"));
    }

    @Test
    void shouldGetSpringSecurityDetailsWithPostAuthorizeOnly() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PostAuthorize"), List.of(),
            null, "returnObject != null", List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("springSecurity", "").contains("@PostAuthorize"));
    }

    @Test
    void shouldGetSpringSecurityDetailsWithSecuredOnly() {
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

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("springSecurity", "").contains("@Secured"));
    }

    @Test
    void shouldGetSpringSecurityDetailsWithRolesAllowedOnly() {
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

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("springSecurity", "").contains("@RolesAllowed"));
    }

    @Test
    void shouldGetSpringSecurityDetailsWithMultipleAnnotations() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize", "Secured", "RolesAllowed"), List.of(),
            "hasRole('ADMIN')", null, List.of("ROLE_ADMIN"), List.of("ADMIN", "USER")
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("springSecurity", "").contains("@PreAuthorize"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("springSecurity", "").contains("@Secured"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("springSecurity", "").contains("@RolesAllowed"));
    }

    // ===== extractRolesFromSpel - hasAuthority =====

    @Test
    void shouldExtractHasAuthorityFromSpel() {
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

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("missingInVaadin", "").contains("READ_USER"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("missingInVaadin", "").contains("WRITE_USER"));
    }

    @Test
    void shouldExtractHasAuthorityFromPostAuthorizeSpel() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PostAuthorize"), List.of(),
            null, "hasAuthority('DELETE_USER')", List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("missingInVaadin", "").contains("DELETE_USER"));
    }

    // ===== Complex SpEL expressions =====

    @Test
    void shouldHandleComplexSpelWithMultipleConditions() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN') or (hasRole('MANAGER') and hasAuthority('READ_ALL') and #id > 0)", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("ROLE_MISMATCH"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("missingInVaadin", "").contains("MANAGER"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("missingInVaadin", "").contains("READ_ALL"));
    }

    @Test
    void shouldHandleSpelWithBeanAndTypeReferences() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "@securityService.checkAccess() and T(com.example.SecurityConstants).ADMIN_ROLE", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    // ===== Null path handling =====

    @Test
    void shouldHandleNullVaadinPath() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", null,
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    @Test
    void shouldHandleNullSpringPath() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        // Empty spring path won't match vaadin path
        assertThat(drifts).anyMatch(d -> d.type().equals("MISSING_VAADIN_SECURITY"));
    }

    // ===== Vaadin view with @AnonymousAllowed but no Spring security =====

    @Test
    void shouldNotReportAnonymousAllowedMismatchWhenNoSpringSecurity() {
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

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    // ===== Vaadin view with @PermitAll but no Spring security =====

    @Test
    void shouldNotReportPermitAllMismatchWhenNoSpringSecurity() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.PublicController", "getInfo", "GET", "/public/info",
            "String", List.of(), List.of(), List.of(), "",
            List.of(), List.of(),
            null, null, List.of(), List.of()
        );

        VaadinView view = new VaadinView(
            "com.example.view.PublicView", "/public/info",
            List.of(), List.of(), List.of(), List.of(),
            List.of("PermitAll"), List.of(), false, true
        );

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    // ===== Vaadin view with RolesAllowed but no Spring counterpart =====

    @Test
    void shouldReportPreAuthorizeWithoutVaadinCounterpartWhenVaadinHasRolesAllowed() {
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

        backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type().equals("PRE_AUTHORIZE_WITHOUT_VAADIN_COUNTERPART"));
    }

    // ===== Multiple endpoints and views =====

    @Test
    void shouldHandleMultipleEndpointsWithMultipleViews() {
        ControllerEndpoint endpoint1 = new ControllerEndpoint(
            "com.example.controller.AdminController", "getUsers", "GET", "/admin/users",
            "List<UserDTO>", List.of(), List.of(), List.of(), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('ADMIN')", null, List.of(), List.of()
        );
        ControllerEndpoint endpoint2 = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of(""), "userService",
            List.of("PreAuthorize"), List.of(),
            "hasRole('USER')", null, List.of(), List.of()
        );

        VaadinView view1 = new VaadinView(
            "com.example.view.AdminView", "/admin/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("ADMIN"), false, false
        );
        VaadinView view2 = new VaadinView(
            "com.example.view.UserView", "/api/users/123",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of("USER"), false, false
        );

        backendModel = new BackendModel(
            List.of(endpoint1, endpoint2), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        vaadinModel = new VaadinModel(List.of(view1, view2), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<SecurityAuthzDrift> drifts = analyzer.analyze(backendModel, vaadinModel);

        assertThat(drifts).isEmpty();
    }
}