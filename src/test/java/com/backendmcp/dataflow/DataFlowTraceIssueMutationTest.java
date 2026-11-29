package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DataFlowTraceIssueMutationTest {
    @Test
    void traceAccessors() {
        DataFlowTrace t = new DataFlowTrace();
        t.setEndpointPath("/p");
        t.setHttpMethod("POST");
        t.setControllerClass("C");
        t.setControllerMethod("m");
        t.setRequestBodyType("Dto");
        t.setServiceClass("S");
        t.setServiceMethod("sm");
        t.setEntities(List.of("E1","E2"));
        assertEquals("/p", t.getEndpointPath());
        assertEquals("POST", t.getHttpMethod());
        assertEquals("C", t.getControllerClass());
        assertEquals("m", t.getControllerMethod());
        assertEquals("Dto", t.getRequestBodyType());
        assertEquals("S", t.getServiceClass());
        assertEquals("sm", t.getServiceMethod());
        assertEquals(List.of("E1","E2"), t.getEntities());
    }
    @Test
    void issueAccessors() {
        DataFlowIssue i = new DataFlowIssue(DataFlowIssueType.N_PLUS_ONE, DataFlowSeverity.HIGH, "/x", "desc", "rec");
        assertEquals(DataFlowIssueType.N_PLUS_ONE, i.getType());
        assertEquals(DataFlowSeverity.HIGH, i.getSeverity());
        assertEquals("/x", i.getLocation());
        assertEquals("desc", i.getDescription());
        assertEquals("rec", i.getRecommendation());
    }
}
