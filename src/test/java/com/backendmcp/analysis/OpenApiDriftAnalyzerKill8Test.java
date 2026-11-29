package com.backendmcp.analysis;

import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.model.OpenApiEndpoint;
import com.backendmcp.model.OpenApiParameter;
import com.backendmcp.model.OpenApiDrift;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiDriftAnalyzerKill8Test {
    @TempDir Path root;

    private ControllerEndpoint controller(String method, String path, String cls, String m,
            List<String> paramNames, List<String> paramTypes, List<String> paramAnns) {
        return new ControllerEndpoint(cls, m, method, path, "String", paramTypes, paramNames, paramAnns, null);
    }

    private OpenApiEndpoint openApi(String method, String path, String opId, List<OpenApiParameter> params, List<String> security) {
        return new OpenApiEndpoint(path, method, opId, null, null, params, null, Map.of(), security, List.of(), false);
    }

    private OpenApiParameter param(String name, String in, boolean required, String schema) {
        return new OpenApiParameter(name, in, null, required, false, false, schema, null, null, null, Map.of());
    }

    @Test
    void checkParameterConsistency_handlesMismatchedListSizes() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkParameterConsistency",
                ControllerEndpoint.class, OpenApiEndpoint.class, List.class);
        m.setAccessible(true);

        // parameterTypes and parameterAnnotations shorter than parameterNames - boundary/negation mutants
        ControllerEndpoint ctrl = controller("GET", "/x/{id}", "C", "g",
                List.of("id", "q"), List.of("String"), List.of("@PathVariable(\"id\")"));
        OpenApiEndpoint oa = openApi("GET", "/x/{id}", "op", List.of(
                param("id", "path", true, "string"),
                param("q", "query", true, "string")
        ), List.of());
        List<OpenApiDrift> drifts = new java.util.ArrayList<>();
        m.invoke(analyzer, ctrl, oa, drifts);
        // q is required in openapi but present in controller names; should not report missing required
        assertTrue(drifts.stream().noneMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER && d.description().contains("'q'")));
    }

    @Test
    void fuzzyControllerMatch_securityConsistencyChecked() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var check = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkControllerVsOpenApi", Map.class, Map.class, List.class);
        check.setAccessible(true);

        ControllerEndpoint ctrl = controller("GET", "/users/{id}", "C", "g", List.of("id"), List.of("String"), List.of("@PathVariable"));
        OpenApiEndpoint oa = openApi("GET", "/users/{userId}", "op", List.of(param("userId","path",true,"string")), List.of("bearerAuth"));
        Map<String, ControllerEndpoint> cMap = new java.util.LinkedHashMap<>();
        cMap.put("GET /users/{id}", ctrl);
        Map<String, OpenApiEndpoint> oMap = new java.util.LinkedHashMap<>();
        oMap.put("GET /users/{userId}", oa);
        List<OpenApiDrift> drifts = new java.util.ArrayList<>();
        check.invoke(analyzer, cMap, oMap, drifts);
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH));
    }

    @Test
    void fuzzyOpenApiVsController_securityConsistencyChecked() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var check = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkOpenApiVsController", Map.class, Map.class, List.class);
        check.setAccessible(true);

        ControllerEndpoint ctrl = controller("GET", "/users/{id}", "C", "g", List.of("id"), List.of("String"), List.of("@PathVariable"));
        OpenApiEndpoint oa = openApi("GET", "/users/{userId}", "op", List.of(param("userId","path",true,"string")), List.of("bearerAuth"));
        Map<String, ControllerEndpoint> cMap = new java.util.LinkedHashMap<>();
        cMap.put("GET /users/{id}", ctrl);
        Map<String, OpenApiEndpoint> oMap = new java.util.LinkedHashMap<>();
        oMap.put("GET /users/{userId}", oa);
        List<OpenApiDrift> drifts = new java.util.ArrayList<>();
        check.invoke(analyzer, cMap, oMap, drifts);
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH));
    }
}
