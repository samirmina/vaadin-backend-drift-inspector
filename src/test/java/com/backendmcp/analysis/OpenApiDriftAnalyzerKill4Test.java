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

class OpenApiDriftAnalyzerKill4Test {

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
    void controllerFuzzyMethodMismatchStillChecksSecurity() {
        ControllerEndpoint c = ce("POST", "/items/{id}", List.of("id"), List.of("String"), List.of("@PathVariable"), "String");
        OpenApiEndpoint o = new OpenApiEndpoint("/items/{itemId}", "GET", "op", "", "", List.of(), null, Map.of(), List.of("bearer"), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
    }

    @Test
    void openApiFuzzyMethodMismatchStillChecksSecurity() {
        ControllerEndpoint c = ce("POST", "/items/{itemId}", List.of("itemId"), List.of("String"), List.of("@PathVariable"), "String");
        OpenApiEndpoint o = new OpenApiEndpoint("/items/{id}", "GET", "op", "", "", List.of(), null, Map.of(), List.of("bearer"), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.SECURITY_MISMATCH);
    }

    @Test
    void requiredParamWithMatchingNameNotReported() {
        ControllerEndpoint c = ce("GET", "/items", List.of("q"), List.of("String"), List.of("@RequestParam"), "String");
        OpenApiParameter p = new OpenApiParameter("q", "query", true, "string");
        OpenApiEndpoint o = new OpenApiEndpoint("/items", "GET", "op", "", "", List.of(p), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER);
    }

    @Test
    void optionalParamMissingNotReported() {
        ControllerEndpoint c = ce("GET", "/items", List.of(), List.of(), List.of(), "String");
        OpenApiParameter p = new OpenApiParameter("q", "query", false, "string");
        OpenApiEndpoint o = new OpenApiEndpoint("/items", "GET", "op", "", "", List.of(p), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER);
    }

    @Test
    void extraNonPathParamNotReportedAsExtraPath() {
        ControllerEndpoint c = ce("GET", "/items", List.of(), List.of(), List.of(), "String");
        OpenApiParameter p = new OpenApiParameter("q", "query", false, "string");
        OpenApiEndpoint o = new OpenApiEndpoint("/items", "GET", "op", "", "", List.of(p), null, Map.of(), List.of(), List.of(), false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).noneMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI);
    }

    @Test
    void fuzzyMatchControllerReturnsNullForUnrelatedPaths() {
        ControllerEndpoint c = ce("GET", "/alpha", List.of(), List.of(), List.of(), "String");
        OpenApiEndpoint o = new OpenApiEndpoint("/beta", "POST", "op");
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI);
    }
}
