package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DataFlowReportTest {

    @Test
    void testDataFlowReportConstruction() {
        var trace = new DataFlowTrace();
        trace.setEndpointPath("/api/test");
        trace.setHttpMethod("GET");
        trace.setControllerClass("TestController");
        trace.setControllerMethod("test");
        
        var issue = new DataFlowIssue(
            DataFlowIssueType.N_PLUS_ONE,
            DataFlowSeverity.HIGH,
            "/api/test",
            "Test issue",
            "Test recommendation"
        );
        
        var report = new DataFlowReport(List.of(trace), List.of(issue));
        
        assertEquals(1, report.getTraces().size());
        assertEquals(1, report.getIssues().size());
        assertEquals("/api/test", report.getTraces().get(0).getEndpointPath());
        assertEquals(DataFlowIssueType.N_PLUS_ONE, report.getIssues().get(0).getType());
        assertEquals(DataFlowReport.SCHEMA_V2, report.getSchemaVersion());
    }

    @Test
    void testDataFlowReportEmpty() {
        var report = new DataFlowReport(List.of(), List.of());
        
        assertTrue(report.getTraces().isEmpty());
        assertTrue(report.getIssues().isEmpty());
        assertEquals(DataFlowReport.SCHEMA_V2, report.getSchemaVersion());
    }

    @Test
    void testDataFlowReportMultipleIssues() {
        var trace = new DataFlowTrace();
        trace.setEndpointPath("/api/test");
        
        var issue1 = new DataFlowIssue(
            DataFlowIssueType.N_PLUS_ONE,
            DataFlowSeverity.HIGH,
            "/api/test",
            "N+1 issue",
            "Use @EntityGraph"
        );
        
        var issue2 = new DataFlowIssue(
            DataFlowIssueType.MISSING_TRANSACTIONAL,
            DataFlowSeverity.MEDIUM,
            "/api/test",
            "Missing @Transactional",
            "Add @Transactional"
        );
        
        var issue3 = new DataFlowIssue(
            DataFlowIssueType.LAZY_LOADING,
            DataFlowSeverity.LOW,
            "/api/test",
            "Lazy loading risk",
            "Use DTO projection"
        );
        
        var report = new DataFlowReport(List.of(trace), List.of(issue1, issue2, issue3));
        
        assertEquals(3, report.getIssues().size());
        assertTrue(report.getIssues().stream().anyMatch(i -> i.getType() == DataFlowIssueType.N_PLUS_ONE));
        assertTrue(report.getIssues().stream().anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL));
        assertTrue(report.getIssues().stream().anyMatch(i -> i.getType() == DataFlowIssueType.LAZY_LOADING));
    }

    @Test
    void testDataFlowReportWithAllIssueTypes() {
        var trace = new DataFlowTrace();
        trace.setEndpointPath("/api/test");
        
        var issues = new java.util.ArrayList<DataFlowIssue>();
        for (DataFlowIssueType type : DataFlowIssueType.values()) {
            issues.add(new DataFlowIssue(
                type,
                DataFlowSeverity.INFO,
                "/api/test",
                "Test " + type,
                "Recommendation for " + type
            ));
        }
        
        var report = new DataFlowReport(List.of(trace), issues);
        
        assertEquals(DataFlowIssueType.values().length, report.getIssues().size());
        for (DataFlowIssueType type : DataFlowIssueType.values()) {
            assertTrue(report.getIssues().stream().anyMatch(i -> i.getType() == type));
        }
    }

    @Test
    void testDataFlowReportWithAllSeverities() {
        var trace = new DataFlowTrace();
        trace.setEndpointPath("/api/test");
        
        var issues = new java.util.ArrayList<DataFlowIssue>();
        for (DataFlowSeverity severity : DataFlowSeverity.values()) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.N_PLUS_ONE,
                severity,
                "/api/test",
                "Test " + severity,
                "Recommendation"
            ));
        }
        
        var report = new DataFlowReport(List.of(trace), issues);
        
        assertEquals(DataFlowSeverity.values().length, report.getIssues().size());
        for (DataFlowSeverity severity : DataFlowSeverity.values()) {
            assertTrue(report.getIssues().stream().anyMatch(i -> i.getSeverity() == severity));
        }
    }
}