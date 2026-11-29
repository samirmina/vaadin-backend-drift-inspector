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

class OpenApiDriftAnalyzerKill7Test {
    @TempDir Path root;

    private ControllerEndpoint controller(String method, String path, String cls, String m,
            List<String> paramNames, List<String> paramTypes, List<String> paramAnns) {
        return new ControllerEndpoint(cls, m, method, path, "String", paramTypes, paramNames, paramAnns, null);
    }

    private OpenApiEndpoint openApi(String method, String path, String opId, List<OpenApiParameter> params) {
        return new OpenApiEndpoint(path, method, opId, null, null, params, null, Map.of(), List.of(), List.of(), false);
    }

    private OpenApiParameter param(String name, String in, boolean required, String schema) {
        return new OpenApiParameter(name, in, null, required, false, false, schema, null, null, null, Map.of());
    }

    @Test
    void fuzzyMatchController_prefersMethodMatchThenPathMatch() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("findFuzzyMatchController", String.class, Map.class);
        m.setAccessible(true);

        ControllerEndpoint wrongMethod = controller("POST", "/users/{userId}", "C", "p", List.of(), List.of(), List.of());
        ControllerEndpoint rightMethod = controller("GET", "/users/{id}", "C", "g", List.of(), List.of(), List.of());
        Map<String, ControllerEndpoint> map = new java.util.LinkedHashMap<>();
        map.put("POST /users/{userId}", wrongMethod);
        map.put("GET /users/{id}", rightMethod);

        Object found = m.invoke(analyzer, "GET /users/{name}", map);
        assertSame(rightMethod, found);

        Map<String, ControllerEndpoint> map2 = new java.util.LinkedHashMap<>();
        map2.put("POST /users/{userId}", wrongMethod);
        Object found2 = m.invoke(analyzer, "GET /users/{name}", map2);
        assertSame(wrongMethod, found2);
    }

    @Test
    void fuzzyMatchController_returnsNullWhenNoPathMatch() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("findFuzzyMatchController", String.class, Map.class);
        m.setAccessible(true);
        Map<String, ControllerEndpoint> map = Map.of(
                "GET /other", controller("GET", "/other", "C", "g", List.of(), List.of(), List.of()));
        assertNull(m.invoke(analyzer, "GET /users/{id}", map));
        assertNull(m.invoke(analyzer, "BAD", map));
    }

    @Test
    void checkParameterConsistency_reportsMissingRequiredAndExtraPathParam() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkParameterConsistency",
                ControllerEndpoint.class, OpenApiEndpoint.class, List.class);
        m.setAccessible(true);

        ControllerEndpoint ctrl = controller("GET", "/users/{id}", "C", "g",
                List.of("id"), List.of("String"), List.of("@PathVariable(\"id\")"));
        OpenApiEndpoint oa = openApi("GET", "/users/{id}", "op", List.of(
                param("id", "path", true, "string"),
                param("filter", "query", true, "string"),
                param("other", "path", false, "string")
        ));
        List<com.backendmcp.model.OpenApiDrift> drifts = new java.util.ArrayList<>();
        m.invoke(analyzer, ctrl, oa, drifts);

        assertTrue(drifts.stream().anyMatch(d -> d.type() == com.backendmcp.model.OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER
                && d.description().contains("filter")));
        assertTrue(drifts.stream().anyMatch(d -> d.type() == com.backendmcp.model.OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI
                && d.description().contains("other")));
    }
}
