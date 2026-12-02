package com.backendmcp.vaadin;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class UserFlowSchemaV2Test {

    @Test
    void nodeDefaultsAndAccessors() {
        UserFlowNode n = new UserFlowNode("id", "label");
        assertEquals("2.0", n.schemaVersion());
        assertEquals("id", n.getId());
        assertEquals("label", n.getLabel());
        assertEquals("HIGH", n.getConfidence());
        assertEquals("USER_FLOW_NODE", n.getRuleId());
        assertEquals(List.of(), n.getEvidence());
        assertEquals(Map.of(), n.getMetadata());
    }

    @Test
    void nodeNormalizesNullsAndBlanks() {
        UserFlowNode n = new UserFlowNode(" ", null, "lbl", " ", "", null, null);
        assertEquals("2.0", n.schemaVersion());
        assertNull(n.getId());
        assertEquals("lbl", n.getLabel());
        assertEquals("HIGH", n.getConfidence());
        assertEquals("USER_FLOW_NODE", n.getRuleId());
        assertEquals(List.of(), n.getEvidence());
        assertEquals(Map.of(), n.getMetadata());
    }

    @Test
    void nodePreservesExplicitValues() {
        UserFlowNode n = new UserFlowNode("1.0", "id", "lbl", "MEDIUM", "RULE", List.of("e"), Map.of("k","v"));
        assertEquals("1.0", n.schemaVersion());
        assertEquals("MEDIUM", n.getConfidence());
        assertEquals("RULE", n.getRuleId());
        assertEquals(List.of("e"), n.getEvidence());
        assertEquals(Map.of("k","v"), n.getMetadata());
    }

    @Test
    void edgeDefaultsAndAccessors() {
        UserFlowEdge e = new UserFlowEdge("/a", "/b", false);
        assertEquals("2.0", e.schemaVersion());
        assertEquals("/a", e.from());
        assertEquals("/b", e.to());
        assertFalse(e.isDynamic());
        assertEquals("HIGH", e.getConfidence());
        assertEquals("USER_FLOW_STATIC_EDGE", e.getRuleId());
        assertEquals(List.of(), e.getEvidence());
        assertEquals(Map.of(), e.getMetadata());
    }

    @Test
    void edgeDynamicDefaultRuleAndNormalization() {
        UserFlowEdge dyn = new UserFlowEdge("/a", "/b", true);
        assertEquals("USER_FLOW_DYNAMIC_EDGE", dyn.getRuleId());
        UserFlowEdge n = new UserFlowEdge("", "f", "t", true, null, " ", null, null);
        assertEquals("2.0", n.schemaVersion());
        assertEquals("HIGH", n.getConfidence());
        assertEquals("USER_FLOW_DYNAMIC_EDGE", n.getRuleId());
        assertEquals(List.of(), n.getEvidence());
        assertEquals(Map.of(), n.getMetadata());
    }

    @Test
    void edgePreservesExplicitValues() {
        UserFlowEdge e = new UserFlowEdge("1.0", "f", "t", false, "LOW", "R", List.of("x"), Map.of("a","b"));
        assertEquals("1.0", e.schemaVersion());
        assertEquals("LOW", e.getConfidence());
        assertEquals("R", e.getRuleId());
        assertEquals(List.of("x"), e.getEvidence());
        assertEquals(Map.of("a","b"), e.getMetadata());
    }
}
