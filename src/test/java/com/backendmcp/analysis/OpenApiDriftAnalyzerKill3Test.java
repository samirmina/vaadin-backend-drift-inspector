package com.backendmcp.analysis;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.model.OpenApiDrift;
import com.backendmcp.model.OpenApiEndpoint;
import com.backendmcp.model.OpenApiParameter;
import com.backendmcp.model.OpenApiResponse;
import com.backendmcp.model.OpenApiSpec;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiDriftAnalyzerKill3Test {

    private BackendModel backend(List<ControllerEndpoint> controllers) {
        return new BackendModel(controllers, List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
    }

    private OpenApiSpec spec(List<OpenApiEndpoint> endpoints) {
        return new OpenApiSpec("3.0.0", "T", "1", "", endpoints, Map.of(), Map.of(), List.of());
    }

    private VaadinModel vaadin(List<VaadinView> views) {
        return new VaadinModel(views, List.of(), List.of(), List.of(), List.of(), Map.of());
    }

    private ControllerEndpoint ce(String method, String path, List<String> names, List<String> types, List<String> anns, String ret) {
        return new ControllerEndpoint("C", "m", method, path, ret, types, names, anns, "s",
                List.of("Mapping"), List.of("RestController"), null, null, List.of(), List.of());
    }

    @Test
    void controllerPathNullIsHandledAsNoPathVariable() {
        ControllerEndpoint c = new ControllerEndpoint("C", "m", "GET", null, "String", List.of(), List.of(), List.of(), "s",
                List.of("GetMapping"), List.of("RestController"), null, null, List.of(), List.of());
        OpenApiEndpoint o = new OpenApiEndpoint("/x/{id}", "GET", "op", "", "", List.of(), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).isNotNull();
    }

    @Test
    void openApiPathNullIsHandledAsNoPathVariable() {
        ControllerEndpoint c = ce("GET", "/x/{id}", List.of("id"), List.of("String"), List.of("@PathVariable"), "String");
        OpenApiEndpoint o = new OpenApiEndpoint(null, "GET", "op", "", "", List.of(), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).isNotNull();
    }

    @Test
    void pathsMatchNullPathReturnsNoFuzzyMatch() {
        ControllerEndpoint c = ce("GET", "/a/{id}", List.of("id"), List.of("String"), List.of("@PathVariable"), "String");
        OpenApiEndpoint o = new OpenApiEndpoint(null, "GET", "op");
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER);
    }

    @Test
    void fuzzyMatchPrefersSameMethodThenAnyMethod() {
        ControllerEndpoint c = ce("GET", "/items/{id}", List.of("id"), List.of("String"), List.of("@PathVariable"), "String");
        OpenApiEndpoint post = new OpenApiEndpoint("/items/{itemId}", "POST", "postOp", "", "", List.of(), null, Map.of(), List.of(), List.of(), false);
        OpenApiEndpoint get = new OpenApiEndpoint("/items/{itemId}", "GET", "getOp", "", "", List.of(), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(post, get)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH
                && "GET /items/{itemId}".equals(d.openApiPath()));
    }

    @Test
    void fuzzyMatchFallsBackToAnyMethodWhenNoSameMethodPath() {
        ControllerEndpoint c = ce("DELETE", "/items/{id}", List.of("id"), List.of("String"), List.of("@PathVariable"), "String");
        OpenApiEndpoint get = new OpenApiEndpoint("/items/{itemId}", "GET", "getOp", "", "", List.of(), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(get)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
    }

    @Test
    void vaadinFuzzyMatchRequiresGetEndpoint() {
        VaadinView view = new VaadinView("V", "/orders/{id}", List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), false, false);
        OpenApiEndpoint post = new OpenApiEndpoint("/orders/{orderId}", "POST", "op");
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of()), spec(List.of(post)), vaadin(List.of(view)));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_VAADIN);
    }

    @Test
    void responseMismatchSchemaTypeCaseInsensitive() {
        ControllerEndpoint c = ce("GET", "/items", List.of(), List.of(), List.of(), "UserDTO");
        OpenApiResponse resp = new OpenApiResponse("ok", "application/json", "userdto");
        OpenApiEndpoint o = new OpenApiEndpoint("/items", "GET", "op", "", "", List.of(), resp, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void missingRequiredAuthorizationParamIsIgnored() {
        ControllerEndpoint c = ce("GET", "/items", List.of(), List.of(), List.of(), "String");
        OpenApiParameter auth = new OpenApiParameter("Authorization", "header", true, "string");
        OpenApiEndpoint o = new OpenApiEndpoint("/items", "GET", "op", "", "", List.of(auth), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER);
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI);
    }

    @Test
    void extractPathVariablesNullPathCoveredViaFuzzyMatch() {
        ControllerEndpoint c = new ControllerEndpoint("C", "m", "GET", null, "String", List.of(), List.of(), List.of(), "s",
                List.of("GetMapping"), List.of("RestController"), null, null, List.of(), List.of());
        OpenApiEndpoint o = new OpenApiEndpoint("/items/{id}", "GET", "op", "", "", List.of(), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI || d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER);
    }

    @Test
    void fuzzyMatchControllerNullPathNoCrash() {
        ControllerEndpoint c = new ControllerEndpoint("C", "m", "GET", null, "String", List.of(), List.of(), List.of(), "s",
                List.of("GetMapping"), List.of("RestController"), null, null, List.of(), List.of());
        OpenApiEndpoint o = new OpenApiEndpoint(null, "GET", "op", "", "", List.of(), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).isNotNull();
    }

    @Test
    void controllerFuzzyMatchAnyMethodPathVariableMismatch() {
        ControllerEndpoint c = ce("DELETE", "/items/{id}", List.of("id"), List.of("String"), List.of("@PathVariable"), "String");
        OpenApiEndpoint get = new OpenApiEndpoint("/items/{itemId}", "POST", "op", "", "", List.of(), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(get)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
    }

    @Test
    void openApiFuzzyMatchAnyMethodPathVariableMismatch() {
        ControllerEndpoint c = ce("POST", "/items/{itemId}", List.of("itemId"), List.of("String"), List.of("@PathVariable"), "String");
        OpenApiEndpoint get = new OpenApiEndpoint("/items/{id}", "DELETE", "op", "", "", List.of(), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(get)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
    }

    @Test
    void responseMismatchWithRefSubstringBothDirections() {
        ControllerEndpoint c = ce("GET", "/items", List.of(), List.of(), List.of(), "com.example.UserDto");
        OpenApiResponse resp = new OpenApiResponse("ok", "application/json", "#/components/schemas/UserDto", true);
        OpenApiEndpoint o = new OpenApiEndpoint("/items", "GET", "op", "", "", List.of(), resp, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void responseMismatchWithSchemaTypeSubstring() {
        ControllerEndpoint c = ce("GET", "/items", List.of(), List.of(), List.of(), "ListString");
        OpenApiResponse resp = new OpenApiResponse("ok", "application/json", "string");
        OpenApiEndpoint o = new OpenApiEndpoint("/items", "GET", "op", "", "", List.of(), resp, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void extraPathParamWithMatchingPathVariableAnnotationIgnored() {
        ControllerEndpoint c = ce("GET", "/items/{id}", List.of("id"), List.of("String"), List.of("@PathVariable(\"id\")"), "String");
        OpenApiParameter p = new OpenApiParameter("id", "path", true, "string");
        OpenApiEndpoint o = new OpenApiEndpoint("/items/{id}", "GET", "op", "", "", List.of(p), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI);
    }

    @Test
    void checkSecurityConsistencyInvokedOnControllerSideFuzzyMatch() {
        ControllerEndpoint c = new ControllerEndpoint("C", "m", "GET", "/secure/{id}", "String",
                List.of("String"), List.of("id"), List.of("@PathVariable"), "s",
                List.of("GetMapping"), List.of("RestController"), null, null, List.of(), List.of());
        OpenApiEndpoint o = new OpenApiEndpoint("/secure/{sid}", "GET", "op", "", "", List.of(), null, Map.of(), List.of("bearer"), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
    }

    @Test
    void checkSecurityConsistencyInvokedOnOpenApiSideFuzzyMatch() {
        ControllerEndpoint c = new ControllerEndpoint("C", "m", "GET", "/secure/{id}", "String",
                List.of("String"), List.of("id"), List.of("@PathVariable"), "s",
                List.of("GetMapping"), List.of("RestController"), null, null, List.of(), List.of());
        OpenApiEndpoint o = new OpenApiEndpoint("/secure/{sid}", "GET", "op", "", "", List.of(), null, Map.of(), List.of("bearer"), List.of(), false);
        // openApi side loop also detects it
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
    }
}
