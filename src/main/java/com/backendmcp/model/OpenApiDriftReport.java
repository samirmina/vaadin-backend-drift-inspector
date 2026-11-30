package com.backendmcp.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;
import java.util.Map;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class OpenApiDriftReport {
    public static final String SCHEMA_V2 = "2.0";
    private final String schemaVersion;
    private final List<OpenApiDrift> drifts;
    private final int totalDrifts;
    private final int criticalCount;
    private final int highCount;
    private final int mediumCount;
    private final int lowCount;
    private final int infoCount;
    private final Map<String, Integer> driftsByType;

    public OpenApiDriftReport(List<OpenApiDrift> drifts,
                              int totalDrifts,
                              int criticalCount,
                              int highCount,
                              int mediumCount,
                              int lowCount,
                              int infoCount,
                              Map<String, Integer> driftsByType) {
        this(SCHEMA_V2, drifts, totalDrifts, criticalCount, highCount, mediumCount, lowCount, infoCount, driftsByType);
    }

    public OpenApiDriftReport(String schemaVersion, List<OpenApiDrift> drifts,
                              int totalDrifts,
                              int criticalCount,
                              int highCount,
                              int mediumCount,
                              int lowCount,
                              int infoCount,
                              Map<String, Integer> driftsByType) {
        this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? SCHEMA_V2 : schemaVersion;
        this.drifts = drifts;
        this.totalDrifts = totalDrifts;
        this.criticalCount = criticalCount;
        this.highCount = highCount;
        this.mediumCount = mediumCount;
        this.lowCount = lowCount;
        this.infoCount = infoCount;
        this.driftsByType = driftsByType;
    }

    public String schemaVersion() { return schemaVersion; }
    public List<OpenApiDrift> drifts() { return drifts; }
    public int totalDrifts() { return totalDrifts; }
    public int criticalCount() { return criticalCount; }
    public int highCount() { return highCount; }
    public int mediumCount() { return mediumCount; }
    public int lowCount() { return lowCount; }
    public int infoCount() { return infoCount; }
    public Map<String, Integer> driftsByType() { return driftsByType; }

    public String toSummary() {
        return "OpenAPI Drift Report (schema " + schemaVersion + "): " + totalDrifts + " drifts" +
                " (critical=" + criticalCount + ", high=" + highCount + ", medium=" + mediumCount + ", low=" + lowCount + ", info=" + infoCount + ")";
    }

    public static OpenApiDriftReport fromDrifts(List<OpenApiDrift> drifts) {
        int[] counts = new int[5]; // CRITICAL, HIGH, MEDIUM, LOW, INFO
        java.util.Map<String, Integer> byType = new java.util.HashMap<>();
        
        for (OpenApiDrift drift : drifts) {
            incrementSeverityCount(drift.severity(), counts);
            String typeName = drift.type().name();
            byType.merge(typeName, 1, Integer::sum);
        }
        
        return new OpenApiDriftReport(
            SCHEMA_V2, drifts, drifts.size(), counts[0], counts[1], counts[2], counts[3], counts[4], byType
        );
    }
    
    private static void incrementSeverityCount(OpenApiDrift.Severity severity, int[] counts) {
        int index = SEVERITY_INDEX.get(severity);
        counts[index]++;
    }
    
    private static final Map<OpenApiDrift.Severity, Integer> SEVERITY_INDEX = Map.of(
        OpenApiDrift.Severity.CRITICAL, 0,
        OpenApiDrift.Severity.HIGH, 1,
        OpenApiDrift.Severity.MEDIUM, 2,
        OpenApiDrift.Severity.LOW, 3,
        OpenApiDrift.Severity.INFO, 4
    );
}