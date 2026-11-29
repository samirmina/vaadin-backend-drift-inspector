package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class DataFlowReportMutationTest {
    @Test
    void countsAndMaps() {
        DataFlowTrace t = new DataFlowTrace();
        DataFlowIssue c = new DataFlowIssue(DataFlowIssueType.N_PLUS_ONE, DataFlowSeverity.CRITICAL, "/a","d","r");
        DataFlowIssue h = new DataFlowIssue(DataFlowIssueType.N_PLUS_ONE, DataFlowSeverity.HIGH, "/a","d","r");
        DataFlowIssue m = new DataFlowIssue(DataFlowIssueType.LAZY_LOADING, DataFlowSeverity.MEDIUM, "/a","d","r");
        DataFlowIssue l = new DataFlowIssue(DataFlowIssueType.MISSING_TRANSACTIONAL, DataFlowSeverity.LOW, "/a","d","r");
        DataFlowReport r = new DataFlowReport(List.of(t), List.of(c,h,m,l));
        assertEquals(1, r.getTotalTraces());
        assertEquals(4, r.getTotalIssues());
        assertEquals(1, r.getCriticalCount());
        assertEquals(1, r.getHighCount());
        assertEquals(1, r.getMediumCount());
        assertEquals(1, r.getLowCount());
        Map<DataFlowIssueType, Long> byType = r.getIssuesByType();
        assertEquals(2L, byType.get(DataFlowIssueType.N_PLUS_ONE));
        assertEquals(1L, byType.get(DataFlowIssueType.LAZY_LOADING));
        Map<DataFlowSeverity, Long> bySev = r.getIssuesBySeverity();
        assertEquals(1L, bySev.get(DataFlowSeverity.CRITICAL));
        assertEquals(1, r.getTraces().size());
        assertEquals(4, r.getIssues().size());
    }
    @Test
    void emptyCounts() {
        DataFlowReport r = new DataFlowReport(List.of(), List.of());
        assertEquals(0, r.getTotalTraces());
        assertEquals(0, r.getTotalIssues());
        assertEquals(0, r.getCriticalCount());
        assertEquals(0, r.getHighCount());
        assertEquals(0, r.getMediumCount());
        assertEquals(0, r.getLowCount());
        assertTrue(r.getIssuesByType().isEmpty());
        assertTrue(r.getIssuesBySeverity().isEmpty());
    }
}
