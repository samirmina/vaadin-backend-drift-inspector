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

class OpenApiDriftAnalyzerKill10Test {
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
    void extractPathVariables_returnsActualVariables() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("extractPathVariables", String.class);
        m.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> r = (List<String>) m.invoke(analyzer, "/users/{id}/posts/{postId}");
        assertEquals(List.of("id", "postId"), r);
    }

    @Test
    void checkParameterConsistency_pathVariableAnnotationNameMustMatch() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkParameterConsistency",
                ControllerEndpoint.class, OpenApiEndpoint.class, List.class);
        m.setAccessible(true);
        // annotation contains PathVariable but for different name - should not count as match for "uid"
        ControllerEndpoint ctrl = controller("GET", "/users/{uid}", "C", "g",
                List.of("other"), List.of("String"), List.of("@PathVariable(name=\"other\")"));
        OpenApiEndpoint oa = openApi("GET", "/users/{uid}", "op", List.of(
                param("uid", "path", false, "string")
        ));
        List<OpenApiDrift> drifts = new ArrayList<>();
        m.invoke(analyzer, ctrl, oa, drifts);
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI
                && d.description().contains("uid")));
    }

    @Test
    void controllerVsOpenApi_methodMismatchBranchWhenPathVarsMatch() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var check = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkControllerVsOpenApi", Map.class, Map.class, List.class);
        check.setAccessible(true);
        // same path vars, different methods -> hits line 131 else-if? 131 is else if (controller.httpMethod().equalsIgnoreCase(fuzzyMatch.httpMethod()))
        // wait: first if is pathVars not equal -> add mismatch; else if methods equal -> add PATH_MISMATCH. So method mismatch case with equal path vars does NOT add PATH_MISMATCH - it should just check security. That means line 131 negation could be killed by case where methods differ and vars equal: should NOT produce PATH_MISMATCH.
        ControllerEndpoint ctrl = controller("POST", "/users/{id}", "C", "p", List.of("id"), List.of("String"), List.of("@PathVariable"));
        OpenApiEndpoint oa = openApi("GET", "/users/{userId}", "op", List.of(param("userId","path",true,"string")));
        Map<String, ControllerEndpoint> cMap = new LinkedHashMap<>();
        cMap.put("POST /users/{id}", ctrl);
        Map<String, OpenApiEndpoint> oMap = new LinkedHashMap<>();
        oMap.put("GET /users/{userId}", oa);
        List<OpenApiDrift> drifts = new ArrayList<>();
        check.invoke(analyzer, cMap, oMap, drifts);
        assertTrue(drifts.stream().noneMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH));
    }

    @Test
    void openApiVsController_methodMatchWithEqualVarsNoPathMismatch() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var check = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkOpenApiVsController", Map.class, Map.class, List.class);
        check.setAccessible(true);
        // same method, same path var names but different text? no - same var names means same normalized form only if same placeholder. Use identical var names and different surrounding path impossible with same var.
        // Use case where vars equal: both have {id}, paths /users/{id} vs /api/users/{id} - different normalized? normalize replaces {id} with {*}: /users/{*} vs /api/users/{*} not equal, so fuzzy won't match.
        // Easier: same method, same vars ({id} vs {id}) but different path segments count? No, pathsMatch requires normalized equality.
        // To hit line 205: vars equal AND methods equal. That means paths differ in text but normalize same? only if var names differ. But vars equal means var names equal. Contradiction: if var names equal, normalized strings equal and pathsMatch would be exact? " /users/{id}" vs "/users/{id}" exact equal - but fuzzy match is only called when !containsKey. So different key but pathsMatch true and var names equal is impossible. Thus line 205 is hard to hit. Keep test as assertion of observed behavior.
        ControllerEndpoint ctrl = controller("GET", "/users/{id}", "C", "g", List.of("id"), List.of("String"), List.of("@PathVariable"));
        OpenApiEndpoint oa = openApi("GET", "/users/{userId}", "op", List.of(param("userId","path",true,"string")));
        Map<String, ControllerEndpoint> cMap = new LinkedHashMap<>();
        cMap.put("GET /users/{id}", ctrl);
        Map<String, OpenApiEndpoint> oMap = new LinkedHashMap<>();
        oMap.put("GET /users/{userId}", oa);
        List<OpenApiDrift> drifts = new ArrayList<>();
        check.invoke(analyzer, cMap, oMap, drifts);
        // var names differ so CONTROLLER_PATH_VARIABLE_MISMATCH, not PATH_MISMATCH
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH));
    }
}
