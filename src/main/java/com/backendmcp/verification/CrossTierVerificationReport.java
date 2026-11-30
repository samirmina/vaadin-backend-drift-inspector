package com.backendmcp.verification;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.vaadin.VaadinModel;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record CrossTierVerificationReport(
    String schemaVersion,
    List<EndpointViewMapping> mappings,
    List<VerificationIssue> issues,
    BackendModel backendModel,
    VaadinModel vaadinModel
) {
    public static final String SCHEMA_V2 = "2.0";

    public CrossTierVerificationReport {
        if (schemaVersion == null || schemaVersion.isBlank()) schemaVersion = SCHEMA_V2;
    }

    public CrossTierVerificationReport(List<EndpointViewMapping> mappings, List<VerificationIssue> issues,
                                       BackendModel backendModel, VaadinModel vaadinModel) {
        this(SCHEMA_V2, mappings, issues, backendModel, vaadinModel);
    }

    public int totalMappings() { return mappings.size(); }
    public int matchedCount() { return (int) mappings.stream().filter(EndpointViewMapping::isMatched).count(); }
    public int missingViewCount() { return (int) mappings.stream().filter(m -> m.status() == MappingStatus.MISSING_VIEW).count(); }
    public int missingEndpointCount() { return (int) mappings.stream().filter(m -> m.status() == MappingStatus.MISSING_ENDPOINT).count(); }
    public int apiOnlyCount() { return (int) mappings.stream().filter(m -> m.status() == MappingStatus.API_ONLY).count(); }
    public int staticViewCount() { return (int) mappings.stream().filter(m -> m.status() == MappingStatus.STATIC_VIEW).count(); }

    public int issueCount() { return issues.size(); }
    public int criticalIssues() { return (int) issues.stream().filter(i -> i.severity() == VerificationIssue.Severity.CRITICAL).count(); }
    public int highIssues() { return (int) issues.stream().filter(i -> i.severity() == VerificationIssue.Severity.HIGH).count(); }
    public int mediumIssues() { return (int) issues.stream().filter(i -> i.severity() == VerificationIssue.Severity.MEDIUM).count(); }
    public int lowIssues() { return (int) issues.stream().filter(i -> i.severity() == VerificationIssue.Severity.LOW).count(); }

    public double matchRate() {
        int total = totalMappings() - apiOnlyCount() - staticViewCount();
        if (total == 0) return 100.0;
        return (double) matchedCount() / total * 100;
    }

    public Map<MappingStatus, Long> statusDistribution() {
        return mappings.stream()
            .collect(Collectors.groupingBy(EndpointViewMapping::status, Collectors.counting()));
    }

    public Map<VerificationIssue.Severity, Long> severityDistribution() {
        return issues.stream()
            .collect(Collectors.groupingBy(VerificationIssue::severity, Collectors.counting()));
    }

    public String toSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Cross-Tier Verification Report ===\n");
        sb.append("Schema Version: ").append(schemaVersion()).append("\n");
        sb.append("Backend endpoints: ").append(backendModel.endpoints().size()).append("\n");
        sb.append("Vaadin views: ").append(vaadinModel.views().size()).append("\n");
        sb.append("Navigation items: ").append(vaadinModel.navigation().size()).append("\n\n");
        
        sb.append("Mapping Status:\n");
        sb.append("  Matched: ").append(matchedCount()).append("\n");
        sb.append("  Missing View: ").append(missingViewCount()).append("\n");
        sb.append("  Missing Endpoint: ").append(missingEndpointCount()).append("\n");
        sb.append("  API Only: ").append(apiOnlyCount()).append("\n");
        sb.append("  Static View: ").append(staticViewCount()).append("\n");
        sb.append("  Match Rate: ").append(String.format("%.1f%%", matchRate())).append("\n\n");
        
        sb.append("Issues:\n");
        sb.append("  Total: ").append(issueCount()).append("\n");
        sb.append("  Critical: ").append(criticalIssues()).append("\n");
        sb.append("  High: ").append(highIssues()).append("\n");
        sb.append("  Medium: ").append(mediumIssues()).append("\n");
        sb.append("  Low: ").append(lowIssues()).append("\n\n");
        
        if (!issues.isEmpty()) {
            sb.append("Top Issues:\n");
            for (VerificationIssue issue : issues.stream()
                .sorted((a, b) -> b.severity().compareTo(a.severity()))
                .limit(10)
                .toList()) {
                sb.append("  [").append(issue.severity()).append("] ")
                  .append(issue.type()).append(" at ").append(issue.location())
                  .append(": ").append(issue.message()).append("\n");
            }
        }
        
        return sb.toString();
    }
}