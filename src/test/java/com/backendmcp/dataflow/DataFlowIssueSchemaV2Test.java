package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class DataFlowIssueSchemaV2Test {
    @Test
    void backwardCompatibleConstructorDefaults() {
        DataFlowIssue issue = new DataFlowIssue(DataFlowIssueType.N_PLUS_ONE, DataFlowSeverity.HIGH, "loc", "desc", "rec");
        assertEquals("HIGH", issue.getConfidence());
        assertEquals("N_PLUS_ONE", issue.getRuleId());
        assertNotNull(issue.getEvidence());
        assertNotNull(issue.getMetadata());
    }

    @Test
    void schemaV2ConstructorPreservesFields() {
        DataFlowIssue issue = new DataFlowIssue(DataFlowIssueType.TAINT_TRACKING, DataFlowSeverity.CRITICAL,
                "loc", "desc", "rec", "HIGH", "TAINT_RULE", List.of("e1"), Map.of("k", "v"));
        assertEquals("HIGH", issue.getConfidence());
        assertEquals("TAINT_RULE", issue.getRuleId());
        assertEquals(List.of("e1"), issue.getEvidence());
        assertEquals(Map.of("k", "v"), issue.getMetadata());
    }
}
