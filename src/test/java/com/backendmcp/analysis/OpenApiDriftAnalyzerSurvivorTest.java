package com.backendmcp.analysis;

import com.backendmcp.model.*;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.vaadin.VaadinModel;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class OpenApiDriftAnalyzerSurvivorTest {

    private BackendModel backend(List<ControllerEndpoint> controllers) {
        return new BackendModel(controllers, List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
    }
    private OpenApiSpec spec(List<OpenApiEndpoint> endpoints) {
        return new OpenApiSpec("3.0.0", "T", "1", "", endpoints, Map.of(), Map.of(), List.of());
    }
    private VaadinModel vaadin() {
        return new VaadinModel(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
    }

    @Test
    void fuzzyMatchControllerPathVarMismatchChecksSecurity() {
        ControllerEndpoint controller = new ControllerEndpoint(
                "C","m","GET","/api/users/{id}","String",List.of("Long"),List.of("id"),List.of("@PathVariable"),
                "s",List.of("GetMapping"),List.of("RestController"),null,null,List.of(),List.of());
        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{userId}","GET","op", null, null, List.of(), null, Map.of(), List.of("bearerAuth"), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(controller)), spec(List.of(openApi)), vaadin());
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
    }

    @Test
    void fuzzyMatchControllerExactPathAfterNormalizeMethodMismatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
                "C","m","POST","/api/users/{id}","String",List.of("Long"),List.of("id"),List.of("@PathVariable"),
                "s",List.of("PostMapping"),List.of("RestController"),null,null,List.of(),List.of());
        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/users/{userId}","GET","op", null, null, List.of(), null, Map.of(), List.of("bearerAuth"), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(controller)), spec(List.of(openApi)), vaadin());
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
    }

    @Test
    void openApiVsControllerPathVarMismatchChecksSecurity() {
        ControllerEndpoint controller = new ControllerEndpoint(
                "C","m","GET","/api/items/{id}","String",List.of("Long"),List.of("id"),List.of("@PathVariable"),
                "s",List.of("GetMapping"),List.of("RestController"),null,null,List.of(),List.of());
        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/items/{itemId}","GET","op", null, null, List.of(), null, Map.of(), List.of("bearerAuth"), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(controller)), spec(List.of(openApi)), vaadin());
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
    }

    @Test
    void openApiVsControllerMethodMismatchChecksSecurity() {
        ControllerEndpoint controller = new ControllerEndpoint(
                "C","m","POST","/api/items/{id}","String",List.of("Long"),List.of("id"),List.of("@PathVariable"),
                "s",List.of("PostMapping"),List.of("RestController"),null,null,List.of(),List.of());
        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/items/{itemId}","GET","op", null, null, List.of(), null, Map.of(), List.of("bearerAuth"), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(controller)), spec(List.of(openApi)), vaadin());
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
    }

    @Test
    void openApiVsControllerSameMethodPathMismatchChecksSecurity() {
        ControllerEndpoint controller = new ControllerEndpoint(
                "C","m","GET","/api/items/{id}","String",List.of("Long"),List.of("id"),List.of("@PathVariable"),
                "s",List.of("GetMapping"),List.of("RestController"),null,null,List.of(),List.of());
        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/items/{itemId}","GET","op", null, null, List.of(), null, Map.of(), List.of("bearerAuth"), List.of(), false);
        // path vars differ -> PATH_VARIABLE_MISMATCH, not PATH_MISMATCH; security checked
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(controller)), spec(List.of(openApi)), vaadin());
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
    }

    @Test
    void parameterConsistencyBoundaryAndNegation() {
        ControllerEndpoint controller = new ControllerEndpoint(
                "C","m","GET","/api/x","String",List.of("String"),List.of("q"),List.of("@RequestParam"),
                "s",List.of("GetMapping"),List.of("RestController"),null,null,List.of(),List.of());
        OpenApiParameter required = new OpenApiParameter("q","query",true,"string");
        OpenApiParameter extraPath = new OpenApiParameter("id","path",true,"integer");
        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/x","GET","op", null, null,
                List.of(required, extraPath), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(controller)), spec(List.of(openApi)), vaadin());
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER && d.description().contains("'q'"));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI && d.description().contains("'id'"));
    }

    @Test
    void responseMismatchMathAndRef() {
        ControllerEndpoint controller = new ControllerEndpoint(
                "C","m","GET","/api/x","UserDTO",List.of(),List.of(),List.of(),
                "s",List.of("GetMapping"),List.of("RestController"),null,null,List.of(),List.of());
        OpenApiResponse resp = new OpenApiResponse("ok","application/json","#/components/schemas/OrderDTO",true);
        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/x","GET","op", null, null,
                List.of(), resp, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(controller)), spec(List.of(openApi)), vaadin());
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH && d.description().contains("OrderDTO"));
    }

    @Test
    void fuzzyMatchControllerReturnsNullWhenNoPathMatch() {
        ControllerEndpoint controller = new ControllerEndpoint(
                "C","m","GET","/api/alpha/{id}","String",List.of("Long"),List.of("id"),List.of("@PathVariable"),
                "s",List.of("GetMapping"),List.of("RestController"),null,null,List.of(),List.of());
        OpenApiEndpoint openApi = new OpenApiEndpoint("/api/beta/{id}","POST","op");
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(controller)), spec(List.of(openApi)), vaadin());
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER);
    }

    @Test
    void pathsMatchNullAndExact() {
        ControllerEndpoint c1 = new ControllerEndpoint("C","m","GET","/api/same","String",List.of(),List.of(),List.of(),"s",List.of("GetMapping"),List.of("RestController"),null,null,List.of(),List.of());
        OpenApiEndpoint o1 = new OpenApiEndpoint("/api/same","GET","op");
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c1)), spec(List.of(o1)), vaadin());
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.PATH_MISMATCH || d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }
}
