package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DataFlowTraceIssueMutation2Test {
    @Test
    void traceGettersReturnAssignedValues() {
        DataFlowTrace t = new DataFlowTrace();
        t.setEndpointPath("/api/x");
        t.setHttpMethod("GET");
        t.setControllerClass("MyController");
        t.setControllerMethod("handle");
        t.setRequestBodyType("Req");
        t.setServiceClass("MyService");
        t.setServiceMethod("doIt");
        t.setEntities(List.of("E"));
        assertEquals("/api/x", t.getEndpointPath());
        assertEquals("GET", t.getHttpMethod());
        assertEquals("MyController", t.getControllerClass());
        assertEquals("handle", t.getControllerMethod());
        assertEquals("Req", t.getRequestBodyType());
        assertEquals("MyService", t.getServiceClass());
        assertEquals("doIt", t.getServiceMethod());
        assertEquals(List.of("E"), t.getEntities());
        assertFalse(t.getControllerClass().isEmpty());
        assertFalse(t.getControllerMethod().isEmpty());
        assertFalse(t.getServiceClass().isEmpty());
    }

    @Test
    void issueRecommendationReturned() {
        DataFlowIssue i = new DataFlowIssue(DataFlowIssueType.N_PLUS_ONE, DataFlowSeverity.LOW, "loc", "desc", "use join fetch");
        assertEquals("use join fetch", i.getRecommendation());
        assertFalse(i.getRecommendation().isEmpty());
        assertEquals("loc", i.getLocation());
        assertEquals("desc", i.getDescription());
    }
}
