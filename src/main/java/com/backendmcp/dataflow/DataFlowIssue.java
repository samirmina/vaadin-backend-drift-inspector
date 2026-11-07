package com.backendmcp.dataflow;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class DataFlowIssue {
    private DataFlowIssueType type;
    private DataFlowSeverity severity;
    private String location;
    private String description;
    private String recommendation;

    public DataFlowIssue(DataFlowIssueType type, DataFlowSeverity severity, String location, 
                         String description, String recommendation) {
        this.type = type;
        this.severity = severity;
        this.location = location;
        this.description = description;
        this.recommendation = recommendation;
    }

    public DataFlowIssueType getType() { return type; }
    public DataFlowSeverity getSeverity() { return severity; }
    public String getLocation() { return location; }
    public String getDescription() { return description; }
    public String getRecommendation() { return recommendation; }
}
