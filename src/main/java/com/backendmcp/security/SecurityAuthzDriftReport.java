package com.backendmcp.security;

import java.util.List;

public record SecurityAuthzDriftReport(
    String schemaVersion,
    List<SecurityAuthzDrift> drifts,
    int totalDrifts,
    int criticalCount,
    int highCount,
    int mediumCount,
    int lowCount,
    int infoCount
) {
    public static final String SCHEMA_V2 = "2.0";

    public SecurityAuthzDriftReport {
        if (schemaVersion == null || schemaVersion.isBlank()) schemaVersion = SCHEMA_V2;
    }

    public SecurityAuthzDriftReport(List<SecurityAuthzDrift> drifts) {
        this(SCHEMA_V2, drifts,
            drifts.size(),
            (int) drifts.stream().filter(d -> d.severity().equals(SecurityAuthzDrift.Severity.CRITICAL.name())).count(),
            (int) drifts.stream().filter(d -> d.severity().equals(SecurityAuthzDrift.Severity.HIGH.name())).count(),
            (int) drifts.stream().filter(d -> d.severity().equals(SecurityAuthzDrift.Severity.MEDIUM.name())).count(),
            (int) drifts.stream().filter(d -> d.severity().equals(SecurityAuthzDrift.Severity.LOW.name())).count(),
            (int) drifts.stream().filter(d -> d.severity().equals(SecurityAuthzDrift.Severity.INFO.name())).count()
        );
    }

    public SecurityAuthzDriftReport(List<SecurityAuthzDrift> drifts,
                                    int totalDrifts, int criticalCount, int highCount,
                                    int mediumCount, int lowCount, int infoCount) {
        this(SCHEMA_V2, drifts, totalDrifts, criticalCount, highCount, mediumCount, lowCount, infoCount);
    }

    public boolean hasCriticalDrifts() {
        return criticalCount > 0;
    }

    public boolean hasHighDrifts() {
        return highCount > 0;
    }

    public String toSummary() {
        return "Security Authz Drift Report (schema " + schemaVersion + "): " + totalDrifts + " drifts" +
                " (critical=" + criticalCount + ", high=" + highCount + ", medium=" + mediumCount + ", low=" + lowCount + ", info=" + infoCount + ")";
    }
}