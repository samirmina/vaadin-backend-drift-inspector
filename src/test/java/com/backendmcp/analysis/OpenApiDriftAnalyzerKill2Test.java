package com.backendmcp.analysis;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.model.*;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class OpenApiDriftAnalyzerKill2Test {

    private BackendModel backend(List<ControllerEndpoint> eps) {
        return new BackendModel(eps, List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
    }
    private VaadinModel vaadin(List<VaadinView> views) { return new VaadinModel(views, List.of(), List.of(), List.of(), List.of(), Map.of()); }
    private OpenApiSpec spec(List<OpenApiEndpoint> eps) {
        return new OpenApiSpec("3.0.0","T","1","",eps,Map.of(),Map.of(),List.of());
    }
    private ControllerEndpoint ce(String m, String path, List<String> pn, List<String> pt, List<String> pa, String ret) {
        return new ControllerEndpoint("C","m",m,path,ret,pt,pn,pa,"");
    }

    @Test
    void pathVariableMismatchOnFuzzyControllerSide() {
        ControllerEndpoint c = ce("GET","/items/{itemId}",List.of(),List.of(),List.of(),"String");
        OpenApiEndpoint o = new OpenApiEndpoint("/items/{id}","GET","op","", "",List.of(),null,Map.of(),List.of(),List.of(),false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH);
    }

    @Test
    void methodMismatchOnFuzzyControllerSide() {
        ControllerEndpoint c = ce("POST","/items/{id}",List.of(),List.of(),List.of(),"String");
        OpenApiEndpoint o = new OpenApiEndpoint("/items/{id}","GET","op","", "",List.of(),null,Map.of(),List.of(),List.of(),false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.METHOD_MISMATCH);
    }

    @Test
    void requiredParamMissingDetected() {
        ControllerEndpoint c = ce("GET","/search",List.of("other"),List.of("String"),List.of(""),"String");
        OpenApiParameter p = new OpenApiParameter("q","query",true,"string");
        OpenApiEndpoint o = new OpenApiEndpoint("/search","GET","op","", "",List.of(p), new OpenApiResponse("200","application/json","string"),Map.of(),List.of(),List.of(),false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER);
    }

    @Test
    void extraPathParamInOpenApiDetected() {
        ControllerEndpoint c = ce("GET","/items/{id}",List.of("id"),List.of("String"),List.of("@PathVariable"),"String");
        OpenApiParameter p1 = new OpenApiParameter("id","path",true,"string");
        OpenApiParameter p2 = new OpenApiParameter("extra","path",true,"string");
        OpenApiEndpoint o = new OpenApiEndpoint("/items/{id}","GET","op","", "",List.of(p1,p2), new OpenApiResponse("200","application/json","String"),Map.of(),List.of(),List.of(),false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI);
    }

    @Test
    void responseTypeMismatchDetected() {
        ControllerEndpoint c = ce("GET","/items",List.of(),List.of(),List.of(),"UserDto");
        OpenApiResponse resp = new OpenApiResponse("200","application/json","#/components/schemas/Order",true);
        OpenApiEndpoint o = new OpenApiEndpoint("/items","GET","op","", "",List.of(), resp,Map.of(),List.of(),List.of(),false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.RESPONSE_MISMATCH);
    }

    @Test
    void nullPathHandledInFuzzyAndExtract() {
        ControllerEndpoint c = ce("GET","/items/{id}",List.of(),List.of(),List.of(),"String");
        OpenApiEndpoint o = new OpenApiEndpoint(null,"GET","op","", "",List.of(),null,Map.of(),List.of(),List.of(),false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of(c)), spec(List.of(o)), vaadin(List.of()));
        assertThat(drifts).isNotNull();
    }

    @Test
    void vaadinFuzzyMatchNoGet() {
        VaadinView v = new VaadinView("V","/orders/{id}",List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),false,false);
        OpenApiEndpoint o = new OpenApiEndpoint("/orders/{orderId}","POST","op","", "",List.of(),null,Map.of(),List.of(),List.of(),false);
        List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backend(List.of()), spec(List.of(o)), vaadin(List.of(v)));
        assertThat(drifts).anyMatch(d -> d.type() == OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI);
    }
}
