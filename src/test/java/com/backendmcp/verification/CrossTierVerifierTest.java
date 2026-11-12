package com.backendmcp.verification;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.BinderUsage;
import com.backendmcp.vaadin.GridUsage;
import com.backendmcp.vaadin.NavigationItem;
import com.backendmcp.vaadin.VaadinComponent;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CrossTierVerifierTest {

    private ControllerEndpoint createEndpoint(String path, String method, String className, List<String> methodAnnotations, List<String> classAnnotations) {
        return new ControllerEndpoint(
            className, "testMethod", method, path, "returnType", 
            List.of(), List.of(), List.of(), "testService",
            methodAnnotations, classAnnotations, null, null, List.of(), List.of()
        );
    }

    private VaadinView createView(String viewClass, String routePath, List<String> securityAnnotations, 
                                  List<String> binderFields, List<String> gridFields, List<String> injectedServices) {
        return new VaadinView(
            viewClass, routePath, injectedServices, binderFields, gridFields, List.of(),
            securityAnnotations, List.of(), false, false
        );
    }

    private BackendModel createBackendModel(List<ControllerEndpoint> endpoints) {
        return new BackendModel(endpoints, List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
    }

    private VaadinModel createVaadinModel(List<VaadinView> views, List<NavigationItem> navigation) {
        return new VaadinModel(views, List.of(), List.of(), List.of(), navigation, Map.of());
    }

    @Test
    void builder_requiresBothModels() {
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of(), List.of());

        assertThatThrownBy(() -> new CrossTierVerifier.Builder().backendModel(backendModel).build())
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Both backendModel and vaadinModel required");

        assertThatThrownBy(() -> new CrossTierVerifier.Builder().vaadinModel(vaadinModel).build())
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Both backendModel and vaadinModel required");
    }

    @Test
    void builder_withBothModels_createsVerifier() {
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of(), List.of());

        CrossTierVerifier verifier = new CrossTierVerifier.Builder()
            .backendModel(backendModel)
            .vaadinModel(vaadinModel)
            .build();

        assertThat(verifier).isNotNull();
    }

    @Test
    void verify_emptyModels_returnsEmptyReport() {
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of(), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.totalMappings()).isZero();
        assertThat(report.issueCount()).isZero();
    }

    @Test
    void verify_matchedEndpointAndView_createsMatchedMapping() {
        ControllerEndpoint endpoint = createEndpoint("/users", "GET", "UserController", List.of(), List.of());
        VaadinView view = createView("UserView", "/users", List.of(), List.of(), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.totalMappings()).isEqualTo(1);
        assertThat(report.matchedCount()).isEqualTo(1);
        assertThat(report.missingViewCount()).isZero();
        assertThat(report.missingEndpointCount()).isZero();
    }

    @Test
    void verify_endpointWithoutView_createsMissingViewMapping() {
        ControllerEndpoint endpoint = createEndpoint("/users", "GET", "UserController", List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.totalMappings()).isEqualTo(1);
        assertThat(report.missingViewCount()).isEqualTo(1);
        assertThat(report.issueCount()).isEqualTo(1);
        assertThat(report.highIssues()).isEqualTo(1);
    }

    @Test
    void verify_apiOnlyEndpoint_createsApiOnlyMapping() {
        ControllerEndpoint endpoint = createEndpoint("/api/users", "GET", "UserController", List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.apiOnlyCount()).isEqualTo(1);
        assertThat(report.issueCount()).isZero();
    }

    @Test
    void verify_actuatorEndpoint_createsApiOnlyMapping() {
        ControllerEndpoint endpoint = createEndpoint("/actuator/health", "GET", "HealthController", List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.apiOnlyCount()).isEqualTo(1);
    }

    @Test
    void verify_swaggerEndpoint_createsApiOnlyMapping() {
        ControllerEndpoint endpoint = createEndpoint("/swagger-ui.html", "GET", "SwaggerController", List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.apiOnlyCount()).isEqualTo(1);
    }

    @Test
    void verify_deleteEndpoint_createsApiOnlyMapping() {
        ControllerEndpoint endpoint = createEndpoint("/users/{id}", "DELETE", "UserController", List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.apiOnlyCount()).isEqualTo(1);
    }

    @Test
    void verify_restControllerAnnotation_createsApiOnlyMapping() {
        ControllerEndpoint endpoint = createEndpoint("/users", "GET", "UserController", List.of(), List.of("@RestController"));
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.apiOnlyCount()).isEqualTo(1);
    }

    @Test
    void verify_viewWithoutEndpoint_createsMissingEndpointMapping() {
        VaadinView view = createView("UserView", "/users", List.of(), List.of(), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.missingEndpointCount()).isEqualTo(1);
        assertThat(report.issueCount()).isEqualTo(1);
        assertThat(report.mediumIssues()).isEqualTo(1);
    }

    @Test
    void verify_staticView_createsStaticViewMapping() {
        VaadinView view = createView("AboutView", "/about", List.of(), List.of(), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.staticViewCount()).isEqualTo(1);
        assertThat(report.issueCount()).isZero();
    }

    @Test
    void verify_viewWithInjectedServices_notStatic() {
        VaadinView view = createView("UserView", "/users", List.of(), List.of(), List.of(), List.of("UserService"));
        
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        // View has injected services, so it's not static - should be MISSING_ENDPOINT
        assertThat(report.missingEndpointCount()).isEqualTo(1);
    }

    @Test
    void verify_viewWithBinderFields_notStatic() {
        VaadinView view = createView("UserView", "/users", List.of(), List.of("name"), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.missingEndpointCount()).isEqualTo(1);
    }

    @Test
    void verify_viewWithGridFields_notStatic() {
        VaadinView view = createView("UserView", "/users", List.of(), List.of(), List.of("name"), List.of());
        
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.missingEndpointCount()).isEqualTo(1);
    }

    @Test
    void verify_pathVariableMatching_works() {
        ControllerEndpoint endpoint = createEndpoint("/users/{id}", "GET", "UserController", List.of(), List.of());
        VaadinView view = createView("UserView", "/users/{id}", List.of(), List.of(), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.matchedCount()).isEqualTo(1);
    }

    @Test
    void verify_colonPathVariableMatching_works() {
        ControllerEndpoint endpoint = createEndpoint("/users/:id", "GET", "UserController", List.of(), List.of());
        VaadinView view = createView("UserView", "/users/:id", List.of(), List.of(), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.matchedCount()).isEqualTo(1);
    }

    @Test
    void verify_navigationConsistency_detectsMissingTarget() {
        VaadinView view = createView("MainView", "", List.of(), List.of(), List.of(), List.of());
        NavigationItem nav = new NavigationItem("/nonexistent", "MainView", "");
        
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of(nav));
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.issueCount()).isEqualTo(1);
        assertThat(report.mediumIssues()).isEqualTo(1);
    }

    @Test
    void verify_navigationConsistency_ignoresExternalLinks() {
        VaadinView view = createView("MainView", "", List.of(), List.of(), List.of(), List.of());
        NavigationItem nav = new NavigationItem("https://example.com", "MainView", "");
        
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of(nav));
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.issueCount()).isZero();
    }

    @Test
    void verify_securityConsistency_detectsMismatch() {
        ControllerEndpoint endpoint = createEndpoint("/admin", "GET", "AdminController", List.of("@PreAuthorize"), List.of());
        VaadinView view = createView("AdminView", "/admin", List.of(), List.of(), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        assertThat(report.issueCount()).isEqualTo(1);
        assertThat(report.highIssues()).isEqualTo(1);
    }

    @Test
    void verify_securityConsistency_matchedRoles_noIssue() {
        ControllerEndpoint endpoint = createEndpoint("/admin", "GET", "AdminController", List.of("@RolesAllowed(\"ADMIN\")"), List.of());
        VaadinView view = createView("AdminView", "/admin", List.of("@RolesAllowed(\"ADMIN\")"), List.of(), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        // Should have no role mismatch issue
        boolean hasRoleMismatch = report.issues().stream()
            .anyMatch(i -> i.type() == VerificationIssue.Type.ROLE_MISMATCH);
        assertThat(hasRoleMismatch).isFalse();
    }

    @Test
    void verify_securityConsistency_roleMismatch_detected() {
        ControllerEndpoint endpoint = createEndpoint("/admin", "GET", "AdminController", List.of("@RolesAllowed(\"ADMIN\")"), List.of());
        VaadinView view = createView("AdminView", "/admin", List.of("@RolesAllowed(\"USER\")"), List.of(), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        boolean hasRoleMismatch = report.issues().stream()
            .anyMatch(i -> i.type() == VerificationIssue.Type.ROLE_MISMATCH);
        assertThat(hasRoleMismatch).isTrue();
    }

    @Test
    void verify_parameterConsistency_pathVariableMissingInView_detectsMismatch() {
        ControllerEndpoint endpoint = createEndpoint("/users/{id}", "GET", "UserController", List.of(), List.of());
        VaadinView view = createView("UserView", "/users/{id}", List.of(), List.of(), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        boolean hasPathVarMismatch = report.issues().stream()
            .anyMatch(i -> i.type() == VerificationIssue.Type.PATH_VARIABLE_MISMATCH);
        assertThat(hasPathVarMismatch).isTrue();
    }

    @Test
    void verify_parameterConsistency_pathVariableInViewBinder_noIssue() {
        ControllerEndpoint endpoint = createEndpoint("/users/{id}", "GET", "UserController", List.of(), List.of());
        VaadinView view = createView("UserView", "/users/{id}", List.of(), List.of("id"), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier.verify();

        boolean hasPathVarMismatch = report.issues().stream()
            .anyMatch(i -> i.type() == VerificationIssue.Type.PATH_VARIABLE_MISMATCH);
        assertThat(hasPathVarMismatch).isFalse();
    }

    @Test
    void verify_normalizePath_handlesVariousFormats() {
        CrossTierVerifier verifier = new CrossTierVerifier(
            createBackendModel(List.of()),
            createVaadinModel(List.of(), List.of())
        );

        // Test private method via reflection or just verify the behavior through verify()
        ControllerEndpoint endpoint = createEndpoint("/api/users/{id}", "GET", "UserController", List.of(), List.of());
        VaadinView view = createView("UserView", "/api/users/{id}", List.of(), List.of(), List.of(), List.of());
        
        BackendModel backendModel = createBackendModel(List.of(endpoint));
        VaadinModel vaadinModel = createVaadinModel(List.of(view), List.of());
        CrossTierVerifier verifier2 = new CrossTierVerifier(backendModel, vaadinModel);

        CrossTierVerificationReport report = verifier2.verify();

        assertThat(report.matchedCount()).isEqualTo(1);
    }
}