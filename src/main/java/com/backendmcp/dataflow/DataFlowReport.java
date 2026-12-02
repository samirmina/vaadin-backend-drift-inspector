package com.backendmcp.dataflow;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class DataFlowReport {
    public static final String SCHEMA_V2 = "2.0";
    private final String schemaVersion;
    private final List<DataFlowTrace> traces;
    private final List<DataFlowIssue> issues;

    public DataFlowReport(List<DataFlowTrace> traces, List<DataFlowIssue> issues) {
        this(SCHEMA_V2, traces, issues);
    }

    public DataFlowReport(String schemaVersion, List<DataFlowTrace> traces, List<DataFlowIssue> issues) {
        this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? SCHEMA_V2 : schemaVersion;
        this.traces = traces;
        this.issues = issues;
    }

    public String getSchemaVersion() { return schemaVersion; }
    public String schemaVersion() { return schemaVersion; }
    public List<DataFlowTrace> getTraces() { return traces; }
    public List<DataFlowIssue> getIssues() { return issues; }
    public int getTotalTraces() { return traces.size(); }
    public int getTotalIssues() { return issues.size(); }
    
    public long getCriticalCount() {
        return issues.stream().filter(i -> i.getSeverity() == DataFlowSeverity.CRITICAL).count();
    }
    public long getHighCount() {
        return issues.stream().filter(i -> i.getSeverity() == DataFlowSeverity.HIGH).count();
    }
    public long getMediumCount() {
        return issues.stream().filter(i -> i.getSeverity() == DataFlowSeverity.MEDIUM).count();
    }
    public long getLowCount() {
        return issues.stream().filter(i -> i.getSeverity() == DataFlowSeverity.LOW).count();
    }

    public Map<DataFlowIssueType, Long> getIssuesByType() {
        return issues.stream()
            .collect(Collectors.groupingBy(DataFlowIssue::getType, Collectors.counting()));
    }
    
    public Map<DataFlowSeverity, Long> getIssuesBySeverity() {
        return issues.stream()
            .collect(Collectors.groupingBy(DataFlowIssue::getSeverity, Collectors.counting()));
    }

    public String toSummary() {
        return "DataFlow Report (schema " + schemaVersion + "): " + traces.size() + " traces, " + issues.size() + " issues" +
                " (critical=" + getCriticalCount() + ", high=" + getHighCount() + ", medium=" + getMediumCount() + ", low=" + getLowCount() + ")";
    }
}