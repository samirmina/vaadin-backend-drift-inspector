package com.backendmcp.security;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class SecurityIntentReport {
    private final List<SecurityFinding> findings;
    private final String schemaVersion = "2.0";

    public SecurityIntentReport(List<SecurityFinding> findings) {
        this.findings = findings;
    }

    public List<SecurityFinding> getFindings() { return findings; }
    public int getTotalFindings() { return findings.size(); }
    public long getCriticalCount() {
        return findings.stream().filter(f -> f.getSeverity() == SecuritySeverity.CRITICAL).count();
    }
    public long getHighCount() {
        return findings.stream().filter(f -> f.getSeverity() == SecuritySeverity.HIGH).count();
    }
    public long getMediumCount() {
        return findings.stream().filter(f -> f.getSeverity() == SecuritySeverity.MEDIUM).count();
    }
    public long getLowCount() {
        return findings.stream().filter(f -> f.getSeverity() == SecuritySeverity.LOW).count();
    }

    public Map<SecurityCategory, Long> getFindingsByCategory() {
        return findings.stream()
            .collect(Collectors.groupingBy(SecurityFinding::getCategory, Collectors.counting()));
    }
    
    public Map<SecuritySeverity, Long> getFindingsBySeverity() {
        return findings.stream()
            .collect(Collectors.groupingBy(SecurityFinding::getSeverity, Collectors.counting()));
    }

    public List<SecurityFinding> getCriticalFindings() {
        return findings.stream()
            .filter(f -> f.getSeverity() == SecuritySeverity.CRITICAL)
            .toList();
    }

    public boolean hasCriticalFindings() {
        return findings.stream().anyMatch(f -> f.getSeverity() == SecuritySeverity.CRITICAL);
    }
    public String schemaVersion() { return schemaVersion; }
    public String getSchemaVersion() { return schemaVersion; }

    public String toSummary() {
        return "Security Intent Report (schema " + schemaVersion + "): " + findings.size() + " findings" +
                " (critical=" + getCriticalCount() + ", high=" + getHighCount() + ", medium=" + getMediumCount() + ", low=" + getLowCount() + ")";
    }
}