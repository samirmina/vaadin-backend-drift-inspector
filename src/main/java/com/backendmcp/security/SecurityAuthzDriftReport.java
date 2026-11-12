package com.backendmcp.security;

import java.util.List;

public record SecurityAuthzDriftReport(
    List<SecurityAuthzDrift> drifts,
    int totalDrifts,
    int criticalCount,
    int highCount,
    int mediumCount,
    int lowCount,
    int infoCount
) {
    public SecurityAuthzDriftReport(List<SecurityAuthzDrift> drifts) {
        this(drifts,
            drifts.size(),
            (int) drifts.stream().filter(d -> d.severity().equals(SecurityAuthzDrift.Severity.CRITICAL.name())).count(),
            (int) drifts.stream().filter(d -> d.severity().equals(SecurityAuthzDrift.Severity.HIGH.name())).count(),
            (int) drifts.stream().filter(d -> d.severity().equals(SecurityAuthzDrift.Severity.MEDIUM.name())).count(),
            (int) drifts.stream().filter(d -> d.severity().equals(SecurityAuthzDrift.Severity.LOW.name())).count(),
            (int) drifts.stream().filter(d -> d.severity().equals(SecurityAuthzDrift.Severity.INFO.name())).count()
        );
    }

    public boolean hasCriticalDrifts() {
        return criticalCount > 0;
    }

    public boolean hasHighDrifts() {
        return highCount > 0;
    }
}