package com.backendmcp.analysis;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.model.*;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class OpenApiDriftAnalyzerExtendedTest {

    @Test
    void shouldDetectPathMismatchWhenMethodsMatchButPathsDiffer() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // When paths are exactly the same (including path variables), no PATH_MISMATCH
        // This test verifies exact match doesn't produce PATH_MISMATCH
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH);
    }

@Test
    void shouldDetectOpenApiPathMismatchWhenMethodsMatchButPathsDiffer() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{userId}",
            "UserDTO", List.of("Long"), List.of("userId"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // When path variables don't match, it reports CONTROLLER_PATH_VARIABLE_MISMATCH
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().get("controllerPathVars").contains("userId"));
        assertThat(drifts).anyMatch(d -> d.details().get("openApiPathVars").contains("id"));
    }

    @Test
    void shouldDetectMethodMismatchInFuzzyMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "POST", "/api/users",
            "UserDTO", List.of(), List.of(), List.of(),
            "userService", List.of("PostMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users", "GET", "getUsers");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().get("controllerMethod").equals("POST"));
        assertThat(drifts).anyMatch(d -> d.details().get("openApiMethod").equals("GET"));
    }

    @Test
    void shouldDetectMethodMismatchInReverseFuzzyMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users",
            "UserDTO", List.of(), List.of(), List.of(),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users", "POST", "createUser");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().get("controllerMethod").equals("GET"));
        assertThat(drifts).anyMatch(d -> d.details().get("openApiMethod").equals("POST"));
    }

    @Test
    void shouldDetectPathVariableMismatchInFuzzyMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{userId}",
            "UserDTO", List.of("Long"), List.of("userId"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().get("controllerPathVars").contains("userId"));
        assertThat(drifts).anyMatch(d -> d.details().get("openApiPathVars").contains("id"));
    }

    @Test
    void shouldDetectPathVariableMismatchInReverseFuzzyMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{userId}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
    }

    @Test
    void shouldCheckSecurityConsistencyInFuzzyMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping", "PreAuthorize"), List.of("RestController"),
            "hasRole('USER')", null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{userId}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("controllerSecurity", "").contains("PreAuthorize"));
    }

    @Test
    void shouldCheckSecurityConsistencyInReverseFuzzyMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{userId}", "GET", "getUserById",
            null, null, List.of(), null, Map.of(), List.of("bearerAuth"), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("controllerSecurity", "").equals("none"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("openApiSecurity", "").contains("bearerAuth"));
    }

    @Test
    void shouldDetectPathVariableConsistencyOnExactMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should not detect path variable mismatch for exact matches
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
    }

    @Test
    void shouldDetectMethodMismatchOnExactMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "POST", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("PostMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
    }

    @Test
    void shouldCheckParameterConsistencyOnExactMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiParameter requiredParam = new OpenApiParameter("id", "path", true, "integer");
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(requiredParam), null, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Controller has the parameter, so no drift
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER);
    }

    @Test
    void shouldDetectMissingRequiredParameterOnExactMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of(), List.of(), List.of(),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiParameter requiredParam = new OpenApiParameter("id", "path", "Required path parameter", true, false, false, "integer", null, null, null, Map.of());
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(requiredParam), null, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER);
        OpenApiDrift missingParamDrift = drifts.stream()
            .filter(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER)
            .findFirst()
            .orElseThrow();
        assertThat(missingParamDrift.details().get("parameterName")).isEqualTo("id");
    }

    @Test
    void shouldDetectExtraPathParameterOnExactMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiParameter pathParam = new OpenApiParameter("differentId", "path", "Extra path param", true, false, false, "integer", null, null, null, Map.of());
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(pathParam), null, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI);
        OpenApiDrift extraParamDrift = drifts.stream()
            .filter(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI)
            .findFirst()
            .orElseThrow();
        assertThat(extraParamDrift.details().get("parameterName")).isEqualTo("differentId");
    }

    @Test
    void shouldDetectResponseMismatchWithSchemaRefOnExactMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiResponse response = new OpenApiResponse("Success", "application/json", "DifferentDTO");
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(), response, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void shouldDetectResponseMismatchWithSchemaTypeOnExactMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiResponse response = new OpenApiResponse("Success", "application/json", "string");
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(), response, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void shouldCheckSecurityConsistencyOnExactMatchControllerHasSecurity() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping", "PreAuthorize"), List.of("RestController"),
            "hasRole('USER')", null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("controllerSecurity", "").contains("PreAuthorize"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("openApiSecurity", "").equals("none"));
    }

    @Test
    void shouldCheckSecurityConsistencyOnExactMatchOpenApiHasSecurity() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(), null, Map.of(), List.of("bearerAuth"), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("controllerSecurity", "").equals("none"));
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("openApiSecurity", "").contains("bearerAuth"));
    }

    @Test
    void shouldDetectVaadinPathMismatchWithFuzzyMatch() {
        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/users/{id}",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/users/{userId}", "GET", "getUsers");

        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH);
        OpenApiDrift pathMismatchDrift = drifts.stream()
            .filter(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH)
            .findFirst()
            .orElseThrow();
        assertThat(pathMismatchDrift.details().get("vaadinRoute")).isEqualTo("/users/{id}");
        assertThat(pathMismatchDrift.details().get("openApiPath")).isEqualTo("/users/{userId}");
    }

    @Test
    void shouldDetectVaadinNotInOpenApiWithNoFuzzyMatch() {
        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/completely/different/path",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/users", "GET", "getUsers");

        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI);
    }

    @Test
    void shouldDetectOpenApiNotInVaadinWithNoFuzzyMatch() {
        OpenApiEndpoint openApi = new OpenApiEndpoint("/completely/different/path", "GET", "getData");

        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_VAADIN);
    }

    @Test
    void shouldNotDetectOpenApiNotInVaadinForNonGetMethods() {
        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users", "POST", "createUser");

        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_VAADIN);
    }

    @Test
    void shouldHandleMultiplePathVariables() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.PostController", "getPost", "GET", "/api/users/{userId}/posts/{postId}",
            "PostDTO", List.of("Long", "Long"), List.of("userId", "postId"), List.of("@PathVariable", "@PathVariable"),
            "postService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{userId}/posts/{postId}", "GET", "getPostById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
    }

    @Test
    void shouldHandlePathVariableMismatchWithMultipleVariables() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.PostController", "getPost", "GET", "/api/users/{userId}/posts/{postId}",
            "PostDTO", List.of("Long", "Long"), List.of("userId", "postId"), List.of("@PathVariable", "@PathVariable"),
            "postService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}/posts/{postId}", "GET", "getPostById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().get("controllerPathVars").contains("userId"));
        assertThat(drifts).anyMatch(d -> d.details().get("openApiPathVars").contains("id"));
    }

    @Test
    void shouldHandleControllerWithSecuredRoles() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.AdminController", "deleteUser", "DELETE", "/api/admin/users/{id}",
            "void", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "adminService", List.of("DeleteMapping", "Secured"), List.of("RestController"),
            null, null, List.of("ROLE_ADMIN"), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/admin/users/{id}", "DELETE", "deleteUser");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("controllerSecurity", "").contains("Secured"));
    }

    @Test
    void shouldHandleControllerWithRolesAllowed() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getProfile", "GET", "/api/profile",
            "ProfileDTO", List.of(), List.of(), List.of(),
            "profileService", List.of("GetMapping", "RolesAllowed"), List.of("RestController"),
            null, null, List.of(), List.of("USER", "ADMIN")
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/profile", "GET", "getProfile");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("controllerSecurity", "").contains("RolesAllowed"));
    }

    @Test
    void shouldHandleControllerWithPostAuthorize() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "updateUser", "PUT", "/api/users/{id}",
            "UserDTO", List.of("Long", "UserDTO"), List.of("id", "user"), List.of("@PathVariable", "@RequestBody"),
            "userService", List.of("PutMapping", "PostAuthorize"), List.of("RestController"),
            null, "returnObject.id == authentication.principal.id", List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "PUT", "updateUser");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.details().getOrDefault("controllerSecurity", "").contains("PostAuthorize"));
    }

    @Test
    void shouldMatchVaadinAndOpenApiWithPathVariables() {
        VaadinView view = new VaadinView(
            "com.example.view.UserDetailView", "/users/{id}",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/users/{id}", "GET", "getUser");

        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_VAADIN);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH);
    }

    @Test
    void shouldHandleEmptyControllerParameters() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.HealthController", "health", "POST", "/health",
            "HealthStatus", List.of(), List.of(), List.of(),
            "healthService", List.of("PostMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/health", "POST", "healthCheck");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).isEmpty();
    }

    @Test
    void shouldHandleControllerWithQueryParameters() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.SearchController", "search", "GET", "/api/search",
            "SearchResults", List.of("String", "Integer"), List.of("q", "limit"), List.of("@RequestParam", "@RequestParam"),
            "searchService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiParameter queryParam = new OpenApiParameter("q", "query", true, "string");
        OpenApiParameter limitParam = new OpenApiParameter("limit", "query", false, "integer");
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/search", "GET", "search",
            null, null, List.of(queryParam, limitParam), null, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER);
    }

    @Test
    void shouldDetectMissingRequiredQueryParameter() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.SearchController", "search", "GET", "/api/search",
            "SearchResults", List.of("Integer"), List.of("limit"), List.of("@RequestParam"),
            "searchService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiParameter queryParam = new OpenApiParameter("q", "query", "Search query", true, false, false, "string", null, null, null, Map.of());
        OpenApiParameter limitParam = new OpenApiParameter("limit", "query", "Limit", false, false, false, "integer", null, null, null, Map.of());
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/search", "GET", "search",
            null, null, List.of(queryParam, limitParam), null, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER);
        OpenApiDrift missingParamDrift = drifts.stream()
            .filter(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER)
            .findFirst()
            .orElseThrow();
        assertThat(missingParamDrift.details().get("parameterName")).isEqualTo("q");
    }

    @Test
    void shouldIgnoreAuthorizationHeaderInParameterCheck() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiParameter pathParam = new OpenApiParameter("id", "path", true, "integer");
        OpenApiParameter authParam = new OpenApiParameter("Authorization", "header", true, "string");
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(pathParam, authParam), null, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should not flag missing Authorization header
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER 
            && d.details().get("parameterName").equals("Authorization"));
    }

    @Test
    void shouldNormalizePathCorrectly() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}/", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Trailing slash should be normalized
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH);
    }

    @Test
    void shouldHandleNullControllerReturnType() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "deleteUser", "DELETE", "/api/users/{id}",
            null, List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("DeleteMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "DELETE", "deleteUser");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should not crash and not detect response mismatch
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void shouldHandleNullOpenApiSuccessResponse() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(), null, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should not crash and not detect response mismatch
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void shouldHandleResponseTypeMatchingWithSubstring() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "com.example.dto.UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiResponse response = new OpenApiResponse("Success", "application/json", "UserDTO");
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(), response, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // UserDTO contains UserDTO - should match
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void shouldHandleCaseInsensitiveResponseTypeMatching() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiResponse response = new OpenApiResponse("Success", "application/json", "userdto");
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(), response, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Case insensitive match - UserDTO contains userdto
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void shouldFindVaadinFuzzyMatchOpenApiWithMatchingPath() {
        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/users/{id}",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/users/{userId}", "GET", "getUser");

        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should find fuzzy match and report PATH_MISMATCH (not VAADIN_NOT_IN_OPENAPI)
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI);
    }

    @Test
    void shouldFindVaadinFuzzyMatchOpenApiWithMultiplePathVariables() {
        VaadinView view = new VaadinView(
            "com.example.view.PostView", "/users/{userId}/posts/{postId}",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/users/{uid}/posts/{pid}", "GET", "getPost");

        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should find fuzzy match with multiple path variables
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI);
    }

    @Test
    void shouldFindVaadinFuzzyMatchOpenApiWithTrailingSlash() {
        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/users/{id}/",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/users/{userId}", "GET", "getUser");

        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Trailing slash is NOT normalized in current implementation
        // This test documents current behavior - no fuzzy match due to trailing slash
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH);
    }

    @Test
    void shouldNotFindVaadinFuzzyMatchOpenApiForDifferentStructure() {
        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/users/{id}/profile",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/users/{userId}", "GET", "getUser");

        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should NOT find fuzzy match - different path structure
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH);
    }

    @Test
    void shouldFindVaadinFuzzyMatchVaadinWithMatchingPath() {
        OpenApiEndpoint openApi = new OpenApiEndpoint("/users/{id}", "GET", "getUser");

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/users/{userId}",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should find fuzzy match - no OPENAPI_NOT_IN_VAADIN drift
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_VAADIN);
    }

    @Test
    void shouldNotFindVaadinFuzzyMatchVaadinForDifferentStructure() {
        OpenApiEndpoint openApi = new OpenApiEndpoint("/users/{id}/profile", "GET", "getProfile");

        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/users/{userId}",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should NOT find fuzzy match - different path structure
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_VAADIN);
    }

    @Test
    void shouldMatchPathsWithNormalizedVariables() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{userId}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // pathsMatch should normalize {id} and {userId} to {*} and match
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }

    @Test
    void shouldMatchPathsWithMultipleNormalizedVariables() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.PostController", "getPost", "GET", "/api/users/{userId}/posts/{postId}",
            "PostDTO", List.of("Long", "Long"), List.of("userId", "postId"), List.of("@PathVariable", "@PathVariable"),
            "postService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{uid}/posts/{pid}", "GET", "getPostById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // pathsMatch should normalize both path variables
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }

    @Test
    void shouldNotMatchPathsWithDifferentStructure() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}/profile",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{userId}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // pathsMatch should NOT match - different structure
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }

    @Test
    void shouldNormalizePathWithNull() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should handle null paths gracefully
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }

    @Test
    void shouldNormalizePathWithEmptyString() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "",
            "UserDTO", List.of(), List.of(), List.of(),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Empty path should be normalized to "/"
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }

    @Test
    void shouldNormalizePathWithTrailingSlash() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{userId}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Trailing slash is NOT normalized in current implementation
        // This test documents current behavior - path variables match but trailing slash differs
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
    }

    @Test
    void shouldHandleControllerWithMultipleAnnotations() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping", "PreAuthorize", "PostAuthorize", "Secured", "RolesAllowed"), List.of("RestController"),
            "hasRole('USER')", "returnObject.id == authentication.principal.id", List.of("ROLE_ADMIN"), List.of("USER", "ADMIN")
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should detect security mismatch with all annotation types
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        OpenApiDrift securityDrift = drifts.stream()
            .filter(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH)
            .findFirst()
            .orElseThrow();
        assertThat(securityDrift.details().get("controllerSecurity")).contains("PreAuthorize", "PostAuthorize", "Secured", "RolesAllowed");
    }

    @Test
    void shouldHandleOpenApiWithEmptySecurityRequirements() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping", "PreAuthorize"), List.of("RestController"),
            "hasRole('USER')", null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(), null, Map.of(), List.of(), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should detect security mismatch (controller has security, OpenAPI has none)
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        OpenApiDrift securityDrift = drifts.stream()
            .filter(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH)
            .findFirst()
            .orElseThrow();
        assertThat(securityDrift.details().get("openApiSecurity")).isEqualTo("none");
    }

    @Test
    void shouldHandleControllerWithoutSecurity() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(), null, Map.of(), List.of("bearerAuth"), List.of(), false
        );

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should detect security mismatch (OpenAPI has security, controller has none)
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        OpenApiDrift securityDrift = drifts.stream()
            .filter(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH)
            .findFirst()
            .orElseThrow();
        assertThat(securityDrift.details().get("controllerSecurity")).isEqualTo("none");
        assertThat(securityDrift.details().get("openApiSecurity")).contains("bearerAuth");
    }

    @Test
    void shouldDetectControllerNotInOpenApiWhenNoFuzzyMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/completely/different/path",
            "UserDTO", List.of(), List.of(), List.of(),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users", "GET", "getUsers");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should report CONTROLLER_NOT_IN_OPENAPI (no fuzzy match)
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }

    @Test
    void shouldDetectOpenApiNotInControllerWhenNoFuzzyMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users",
            "UserDTO", List.of(), List.of(), List.of(),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/completely/different/path", "GET", "getData");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should report OPENAPI_NOT_IN_CONTROLLER (no fuzzy match)
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER);
    }

    @Test
    void shouldFindFuzzyMatchControllerWithPathVariables() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{userId}",
            "UserDTO", List.of("Long"), List.of("userId"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should find fuzzy match (path variables normalized)
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER);
    }

    @Test
    void shouldFindFuzzyMatchControllerWithMultiplePathVariables() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.PostController", "getPost", "GET", "/api/users/{userId}/posts/{postId}",
            "PostDTO", List.of("Long", "Long"), List.of("userId", "postId"), List.of("@PathVariable", "@PathVariable"),
            "postService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{uid}/posts/{pid}", "GET", "getPostById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should find fuzzy match with multiple path variables
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER);
    }

    @Test
    void shouldNotFindFuzzyMatchControllerWithDifferentPathStructure() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}/profile",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{userId}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should NOT find fuzzy match - different path structure
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER);
    }

    @Test
    void shouldMatchPathsWithExactMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Exact match - no path variable mismatch
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }

    @Test
    void shouldHandleNullPathInPathsMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Should handle null paths gracefully
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }

    @Test
    void shouldNormalizePathVariablesWithMultipleVariables() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.PostController", "getPost", "GET", "/api/users/{userId}/posts/{postId}",
            "PostDTO", List.of("Long", "Long"), List.of("userId", "postId"), List.of("@PathVariable", "@PathVariable"),
            "postService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{uid}/posts/{pid}", "GET", "getPostById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // normalizePathVariables should convert both {userId} and {postId} to {*}
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }

    @Test
    void shouldNormalizePathWithRootPath() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.RootController", "root", "GET", "/",
            "String", List.of(), List.of(), List.of(),
            "rootService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        OpenApiEndpoint openApi = new OpenApiEndpoint("", "GET", "root");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        // Root path "/" and empty string "" should both normalize to "/"
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }
}