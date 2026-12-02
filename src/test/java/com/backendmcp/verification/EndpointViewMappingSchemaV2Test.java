package com.backendmcp.verification;

import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class EndpointViewMappingSchemaV2Test {

    private ControllerEndpoint ep() {
        return new ControllerEndpoint("C","m","GET","/api/x","void",List.of(),List.of(),List.of(),"S.m");
    }
    private VaadinView view() {
        return new VaadinView("V","/x",List.of(),List.of(),List.of(),List.of());
    }

    @Test
    void defaultsFromCompactConstructor() {
        EndpointViewMapping m = new EndpointViewMapping(ep(), view(), MappingStatus.MATCHED);
        assertEquals("2.0", m.schemaVersion());
        assertEquals("HIGH", m.confidence());
        assertEquals("ENDPOINT_VIEW_MATCHED", m.ruleId());
        assertEquals(List.of(), m.evidence());
        assertEquals(Map.of(), m.metadata());
        assertTrue(m.isMatched());
        assertFalse(m.hasIssue());
        assertEquals("/api/x", m.getPath());
        assertTrue(m.getDescription().contains("Matched"));
    }

    @Test
    void normalizesNullAndBlankFields() {
        EndpointViewMapping m = new EndpointViewMapping(" ", ep(), null, MappingStatus.MISSING_VIEW, " ", "", null, null);
        assertEquals("2.0", m.schemaVersion());
        assertEquals("HIGH", m.confidence());
        assertEquals("ENDPOINT_VIEW_MISSING_VIEW", m.ruleId());
        assertEquals(List.of(), m.evidence());
        assertEquals(Map.of(), m.metadata());
        assertTrue(m.hasIssue());
        assertEquals("/api/x", m.getPath());
    }

    @Test
    void preservesExplicitValues() {
        EndpointViewMapping m = new EndpointViewMapping("1.0", null, view(), MappingStatus.MISSING_ENDPOINT, "LOW", "R", List.of("e"), Map.of("k","v"));
        assertEquals("1.0", m.schemaVersion());
        assertEquals("LOW", m.confidence());
        assertEquals("R", m.ruleId());
        assertEquals(List.of("e"), m.evidence());
        assertEquals(Map.of("k","v"), m.metadata());
        assertTrue(m.hasIssue());
        assertEquals("/x", m.getPath());
        assertTrue(m.getDescription().contains("Missing endpoint"));
    }

    @Test
    void statusDescriptionsAndUnknownPath() {
        assertTrue(new EndpointViewMapping(ep(), null, MappingStatus.API_ONLY).getDescription().contains("API-only"));
        assertTrue(new EndpointViewMapping(null, view(), MappingStatus.STATIC_VIEW).getDescription().contains("Static view"));
        EndpointViewMapping unknown = new EndpointViewMapping(null, null, null);
        assertEquals("unknown", unknown.getPath());
        assertEquals("Unknown", unknown.getDescription());
        assertFalse(unknown.hasIssue());
    }
}
