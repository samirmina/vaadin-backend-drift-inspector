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

class OpenApiDriftAnalyzerTest {

    @Test
    void shouldDetectControllerNotInOpenApi() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        BackendModel backendModel = new BackendModel(
            List.of(endpoint), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
        assertThat(drifts).anyMatch(d -> d.details().get("controllerClass").equals("com.example.controller.UserController"));
    }

    @Test
    void shouldDetectOpenApiNotInController() {
        OpenApiEndpoint endpoint = new OpenApiEndpoint("/api/users", "GET", "getUsers");
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(endpoint), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER);
    }

    @Test
    void shouldMatchControllerAndOpenApiWithSamePath() {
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

        // Should not detect CONTROLLER_NOT_IN_OPENAPI or OPENAPI_NOT_IN_CONTROLLER
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER);
    }

    @Test
    void shouldDetectPathVariableMismatch() {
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
    void shouldDetectMethodMismatch() {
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
    void shouldDetectMissingRequiredParameter() {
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

        // The controller has the parameter, so no drift should be detected for missing parameter
        // But if we remove the parameter from controller, it should be detected
        ControllerEndpoint controllerWithoutParam = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of(), List.of(), List.of(),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );

        BackendModel backendModel2 = new BackendModel(
            List.of(controllerWithoutParam), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        List<OpenApiDrift> drifts2 = analyzer.analyze(backendModel2, openApiSpec, vaadinModel);
        assertThat(drifts2).anyMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER);
    }

    @Test
    void shouldDetectVaadinNotInOpenApi() {
        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/users",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );

        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI);
    }

    @Test
    void shouldDetectOpenApiNotInVaadin() {
        OpenApiEndpoint endpoint = new OpenApiEndpoint("/users", "GET", "getUsers");
        
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(endpoint), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        BackendModel backendModel = new BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = analyzer.analyze(backendModel, openApiSpec, vaadinModel);

        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_VAADIN);
    }

    @Test
    void shouldMatchVaadinAndOpenApiGetEndpoint() {
        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/users",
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

        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_VAADIN);
    }

    @Test
    void shouldDetectResponseTypeMismatch() {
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
    void shouldDetectSecurityMismatchControllerHasSecurityOpenApiDoesNot() {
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
    void shouldDetectSecurityMismatchOpenApiHasSecurityControllerDoesNot() {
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
    void shouldDetectPathMismatchWhenVarsMatchButPathsDiffer() {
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

        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backendModel, openApiSpec, vaadinModel);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
    }

    @Test
    void shouldDetectSecurityMismatchOnFuzzyMatchControllerSide() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{userId}",
            "UserDTO", List.of("Long"), List.of("userId"), List.of("@PathVariable"),
            "userService", List.of("GetMapping", "PreAuthorize"), List.of("RestController"),
            "hasRole('USER')", null, List.of(), List.of()
        );
        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{id}", "GET", "getUserById");

        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backendModel, openApiSpec, vaadinModel);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
    }

    @Test
    void shouldDetectSecurityMismatchOnFuzzyMatchOpenApiSide() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{userId}",
            "UserDTO", List.of("Long"), List.of("userId"), List.of("@PathVariable"),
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

        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backendModel, openApiSpec, vaadinModel);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
    }

    @Test
    void shouldDetectExtraPathParamInOpenApi() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable(\"id\")"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );
        OpenApiParameter idParam = new OpenApiParameter("id", "path", true, "integer");
        OpenApiParameter extra = new OpenApiParameter("extra", "path", true, "string");
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(idParam, extra), null, Map.of(), List.of(), List.of(), false
        );
        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backendModel, openApiSpec, vaadinModel);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI
                && d.details().get("parameterName").equals("extra"));
    }

    @Test
    void shouldIgnoreAuthorizationParamAndNonPathExtra() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users",
            "UserDTO", List.of(), List.of(), List.of(),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );
        OpenApiParameter auth = new OpenApiParameter("Authorization", "header", true, "string");
        OpenApiParameter query = new OpenApiParameter("q", "query", false, "string");
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users", "GET", "getUsers",
            null, null, List.of(auth, query), null, Map.of(), List.of(), List.of(), false
        );
        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backendModel, openApiSpec, vaadinModel);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI);
    }

    @Test
    void shouldHandleNullPathsInNormalization() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.C", "m", "GET", null,
            "String", List.of(), List.of(), List.of(),
            "", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );
        OpenApiEndpoint openApi = new OpenApiEndpoint(null, "GET", "op");
        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backendModel, openApiSpec, vaadinModel);
        assertThat(drifts).isNotNull();
    }

    @Test
    void shouldDetectResponseSchemaRefMismatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );
        OpenApiResponse response = new OpenApiResponse("ok", "application/json", "#/components/schemas/OtherDTO", true);
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(), response, Map.of(), List.of(), List.of(), false
        );
        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backendModel, openApiSpec, vaadinModel);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH
                && d.details().get("openApiSchemaRef").equals("#/components/schemas/OtherDTO"));
    }

    @Test
    void shouldNotFlagMatchingResponseTypes() {
        ControllerEndpoint controller = new ControllerEndpoint(
            "com.example.controller.UserController", "getUser", "GET", "/api/users/{id}",
            "UserDTO", List.of("Long"), List.of("id"), List.of("@PathVariable"),
            "userService", List.of("GetMapping"), List.of("RestController"),
            null, null, List.of(), List.of()
        );
        OpenApiResponse response = new OpenApiResponse("ok", "application/json", "UserDTO");
        OpenApiEndpoint openApi = new OpenApiEndpoint(
            "/api/users/{id}", "GET", "getUserById",
            null, null, List.of(), response, Map.of(), List.of(), List.of(), false
        );
        BackendModel backendModel = new BackendModel(
            List.of(controller), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        VaadinModel vaadinModel = new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backendModel, openApiSpec, vaadinModel);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void shouldDetectVaadinFuzzyPathMismatch() {
        VaadinView view = new VaadinView(
            "com.example.view.UserView", "/users/{id}",
            List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );
        OpenApiEndpoint openApi = new OpenApiEndpoint("/users/{userId}", "GET", "getUser");
        VaadinModel vaadinModel = new VaadinModel(List.of(view), List.of(), List.of(), List.of(), List.of(), Map.of());
        OpenApiSpec openApiSpec = new OpenApiSpec("3.0.0", "Test", "1.0.0", "", List.of(openApi), Map.of(), Map.of(), List.of());
        BackendModel backendModel = new BackendModel(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backendModel, openApiSpec, vaadinModel);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH
                && "com.example.view.UserView".equals(d.location()));
    }
}