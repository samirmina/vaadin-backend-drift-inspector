package com.backendmcp.analysis;

import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.model.OpenApiEndpoint;
import com.backendmcp.model.OpenApiParameter;
import com.backendmcp.model.OpenApiDrift;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiDriftAnalyzerKill11Test {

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
    void extractPathVariables_noVarsReturnsEmptyList() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("extractPathVariables", String.class);
        m.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> r = (List<String>) m.invoke(analyzer, "/users/all");
        assertNotNull(r);
        assertTrue(r.isEmpty());
        assertEquals(0, r.size());
    }

    @Test
    void checkParameterConsistency_pathVarAnnotationMustContainParamName() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkParameterConsistency",
                ControllerEndpoint.class, OpenApiEndpoint.class, List.class);
        m.setAccessible(true);
        // PathVariable annotation present but does not contain param name -> should report EXTRA_PARAMETER_IN_OPENAPI
        ControllerEndpoint ctrl = controller("GET", "/users/{uid}", "C", "g",
                List.of("id"), List.of("String"), List.of("@PathVariable"));
        OpenApiEndpoint oa = openApi("GET", "/users/{uid}", "op", List.of(
                param("uid", "path", false, "string")
        ));
        List<OpenApiDrift> drifts = new ArrayList<>();
        m.invoke(analyzer, ctrl, oa, drifts);
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI));
    }

    @Test
    void controllerVsOpenApi_equalVarsDifferentMethods_noPathMismatchDrift() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var check = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkControllerVsOpenApi", Map.class, Map.class, List.class);
        check.setAccessible(true);
        ControllerEndpoint ctrl = controller("POST", "/users/{id}", "C", "p", List.of("id"), List.of("String"), List.of("@PathVariable"));
        OpenApiEndpoint oa = openApi("GET", "/users/{userId}", "op", List.of(param("userId","path",true,"string")));
        Map<String, ControllerEndpoint> cMap = new LinkedHashMap<>();
        cMap.put("POST /users/{id}", ctrl);
        Map<String, OpenApiEndpoint> oMap = new LinkedHashMap<>();
        oMap.put("GET /users/{userId}", oa);
        List<OpenApiDrift> drifts = new ArrayList<>();
        check.invoke(analyzer, cMap, oMap, drifts);
        assertFalse(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH));
        // should have method mismatch
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH));
    }

    @Test
    void openApiVsController_equalVarsDifferentMethods_noPathMismatchDrift() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var check = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkOpenApiVsController", Map.class, Map.class, List.class);
        check.setAccessible(true);
        ControllerEndpoint ctrl = controller("POST", "/users/{id}", "C", "p", List.of("id"), List.of("String"), List.of("@PathVariable"));
        OpenApiEndpoint oa = openApi("GET", "/users/{userId}", "op", List.of(param("userId","path",true,"string")));
        Map<String, ControllerEndpoint> cMap = new LinkedHashMap<>();
        cMap.put("POST /users/{id}", ctrl);
        Map<String, OpenApiEndpoint> oMap = new LinkedHashMap<>();
        oMap.put("GET /users/{userId}", oa);
        List<OpenApiDrift> drifts = new ArrayList<>();
        check.invoke(analyzer, cMap, oMap, drifts);
        assertFalse(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH));
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH));
    }

    @Test
    void controllerVsOpenApi_sameVarsDifferentMethods_noPathMismatch() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var check = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkControllerVsOpenApi", Map.class, Map.class, List.class);
        check.setAccessible(true);
        ControllerEndpoint ctrl = controller("POST", "/users/{id}", "C", "p", List.of("id"), List.of("String"), List.of("@PathVariable"));
        OpenApiEndpoint oa = openApi("GET", "/users/{id}", "op", List.of(param("id","path",true,"string")));
        Map<String, ControllerEndpoint> cMap = new LinkedHashMap<>();
        cMap.put("POST /users/{id}", ctrl);
        Map<String, OpenApiEndpoint> oMap = new LinkedHashMap<>();
        oMap.put("GET /users/{id}", oa);
        List<OpenApiDrift> drifts = new ArrayList<>();
        check.invoke(analyzer, cMap, oMap, drifts);
        assertFalse(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH));
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH));
    }

    @Test
    void openApiVsController_sameVarsDifferentMethods_noPathMismatch() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var check = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkOpenApiVsController", Map.class, Map.class, List.class);
        check.setAccessible(true);
        ControllerEndpoint ctrl = controller("POST", "/users/{id}", "C", "p", List.of("id"), List.of("String"), List.of("@PathVariable"));
        OpenApiEndpoint oa = openApi("GET", "/users/{id}", "op", List.of(param("id","path",true,"string")));
        Map<String, ControllerEndpoint> cMap = new LinkedHashMap<>();
        cMap.put("POST /users/{id}", ctrl);
        Map<String, OpenApiEndpoint> oMap = new LinkedHashMap<>();
        oMap.put("GET /users/{id}", oa);
        List<OpenApiDrift> drifts = new ArrayList<>();
        check.invoke(analyzer, cMap, oMap, drifts);
        assertFalse(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH));
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH));
    }

    @Test
    void extractPathVariables_withVar_returnsActualVar() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("extractPathVariables", String.class);
        m.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> r = (List<String>) m.invoke(analyzer, "/users/{id}/orders/{orderId}");
        assertEquals(List.of("id", "orderId"), r);
        assertFalse(r.isEmpty());
        assertEquals(2, r.size());
    }

    @Test
    void extractPathVariables_emptyListIsNotReturnedWhenVarsExist() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("extractPathVariables", String.class);
        m.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> r = (List<String>) m.invoke(analyzer, "/x/{a}");
        assertEquals(List.of("a"), r);
        assertNotEquals(List.of(), r);
    }

    @Test
    void checkParameterConsistency_pathVarAnnotationContainsParamName_noExtraDrift() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkParameterConsistency",
                ControllerEndpoint.class, OpenApiEndpoint.class, List.class);
        m.setAccessible(true);
        ControllerEndpoint ctrl = controller("GET", "/users/{uid}", "C", "g",
                List.of("uid"), List.of("String"), List.of("@PathVariable(\"uid\")"));
        OpenApiEndpoint oa = openApi("GET", "/users/{uid}", "op", List.of(
                param("uid", "path", false, "string")
        ));
        List<OpenApiDrift> drifts = new ArrayList<>();
        m.invoke(analyzer, ctrl, oa, drifts);
        assertFalse(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI));
    }

    @Test
    void checkParameterConsistency_pathVarAnnotationWithoutParamName_reportsExtra() throws Exception {
        OpenApiDriftAnalyzer analyzer = new OpenApiDriftAnalyzer();
        var m = OpenApiDriftAnalyzer.class.getDeclaredMethod("checkParameterConsistency",
                ControllerEndpoint.class, OpenApiEndpoint.class, List.class);
        m.setAccessible(true);
        ControllerEndpoint ctrl = controller("GET", "/users/{uid}", "C", "g",
                List.of("other"), List.of("String"), List.of("@PathVariable(\"other\")"));
        OpenApiEndpoint oa = openApi("GET", "/users/{uid}", "op", List.of(
                param("uid", "path", false, "string")
        ));
        List<OpenApiDrift> drifts = new ArrayList<>();
        m.invoke(analyzer, ctrl, oa, drifts);
        assertTrue(drifts.stream().anyMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI));
    }

}
