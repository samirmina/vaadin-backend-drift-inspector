package com.backendmcp.analysis;

import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.model.OpenApiEndpoint;
import com.backendmcp.model.OpenApiParameter;
import com.backendmcp.model.OpenApiDrift;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiDriftAnalyzerKill9Test {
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
    void extractPathVariables_nullReturnsEmpty() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("extractPathVariables", String.class);
        m.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> r = (List<String>) m.invoke(analyzer, (Object) null);
        assertNotNull(r);
        assertTrue(r.isEmpty());
    }

    @Test
    void findFuzzyMatchOpenApi_prefersMethodMatch() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("findFuzzyMatchOpenApi", String.class, Map.class);
        m.setAccessible(true);
        OpenApiEndpoint wrongMethod = openApi("POST", "/users/{userId}", "p", List.of());
        OpenApiEndpoint rightMethod = openApi("GET", "/users/{id}", "g", List.of());
        Map<String, OpenApiEndpoint> map = new LinkedHashMap<>();
        map.put("POST /users/{userId}", wrongMethod);
        map.put("GET /users/{id}", rightMethod);
        Object found = m.invoke(analyzer, "GET /users/{name}", map);
        assertSame(rightMethod, found);
    }

    @Test
    void controllerVsOpenApi_fuzzyPathVarMatchWithSameMethodNoPathMismatch() throws Exception {
        // Covers line 131 branch: when path vars match and methods match, no PATH_MISMATCH drift should be added in that else-if
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var check = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkControllerVsOpenApi", Map.class, Map.class, List.class);
        check.setAccessible(true);
        ControllerEndpoint ctrl = controller("GET", "/users/{id}", "C", "g", List.of("id"), List.of("String"), List.of("@PathVariable"));
        // different path text but same normalized vars and same method - fuzzy match, vars equal, methods equal -> no PATH_MISMATCH from line 131-143
        OpenApiEndpoint oa = openApi("GET", "/users/{userId}", "op", List.of(param("userId","path",true,"string")));
        Map<String, ControllerEndpoint> cMap = new LinkedHashMap<>();
        cMap.put("GET /users/{id}", ctrl);
        Map<String, OpenApiEndpoint> oMap = new LinkedHashMap<>();
        oMap.put("GET /users/{userId}", oa);
        List<OpenApiDrift> drifts = new ArrayList<>();
        check.invoke(analyzer, cMap, oMap, drifts);
        assertTrue(drifts.stream().noneMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH));
    }

    @Test
    void openApiVsController_fuzzyBranches() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var check = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkOpenApiVsController", Map.class, Map.class, List.class);
        check.setAccessible(true);

        // method mismatch branch (176)
        ControllerEndpoint ctrlPost = controller("POST", "/users/{id}", "C", "p", List.of("id"), List.of("String"), List.of("@PathVariable"));
        OpenApiEndpoint oaGet = openApi("GET", "/users/{userId}", "op", List.of(param("userId","path",true,"string")));
        Map<String, ControllerEndpoint> cMap = new LinkedHashMap<>();
        cMap.put("POST /users/{id}", ctrlPost);
        Map<String, OpenApiEndpoint> oMap = new LinkedHashMap<>();
        oMap.put("GET /users/{userId}", oaGet);
        List<OpenApiDrift> drifts = new ArrayList<>();
        check.invoke(analyzer, cMap, oMap, drifts);
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH));

        // path var mismatch branch (193)
        ControllerEndpoint ctrl2 = controller("GET", "/users/{id}/posts/{pid}", "C", "g", List.of("id","pid"), List.of("String","String"), List.of("@PathVariable","@PathVariable"));
        OpenApiEndpoint oa2 = openApi("GET", "/users/{userId}/posts/{postId}", "op2", List.of(param("userId","path",true,"string")));
        Map<String, ControllerEndpoint> cMap2 = new LinkedHashMap<>();
        cMap2.put("GET /users/{id}/posts/{pid}", ctrl2);
        Map<String, OpenApiEndpoint> oMap2 = new LinkedHashMap<>();
        oMap2.put("GET /users/{userId}/posts/{postId}", oa2);
        List<OpenApiDrift> drifts2 = new ArrayList<>();
        check.invoke(analyzer, cMap2, oMap2, drifts2);
        assertTrue(drifts2.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH));
    }

    @Test
    void checkParameterConsistency_pathVarAnnotationMatchPreventsExtraParam() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkParameterConsistency",
                ControllerEndpoint.class, OpenApiEndpoint.class, List.class);
        m.setAccessible(true);
        ControllerEndpoint ctrl = controller("GET", "/users/{uid}", "C", "g",
                List.of("uid"), List.of("String"), List.of("@PathVariable(name=\"uid\")"));
        OpenApiEndpoint oa = openApi("GET", "/users/{uid}", "op", List.of(
                param("uid", "path", false, "string")
        ));
        List<OpenApiDrift> drifts = new ArrayList<>();
        m.invoke(analyzer, ctrl, oa, drifts);
        assertTrue(drifts.stream().noneMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI));
    }
}
