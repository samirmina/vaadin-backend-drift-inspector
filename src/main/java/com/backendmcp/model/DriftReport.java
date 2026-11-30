package com.backendmcp.model;

import com.backendmcp.security.SecurityAuthzDrift;
import com.backendmcp.security.SecurityAuthzDriftReport;
import java.util.List;

/**
 * Drift analysis report — the in-memory result of comparing a Spring Boot backend
 * against a Vaadin frontend. Used by the MCP analyze_drift tool.
 */
public record DriftReport(
    String schemaVersion,
    List<OrphanedBinding> orphanedVaadinBindings,
    List<MissingUiFeature> missingUiForBackendFeatures,
    List<StructuralIssue> structuralIssues,
    List<SecurityAuthzDrift> securityAuthzDrifts,
    SecurityAuthzDriftReport securityAuthzDriftReport,
    List<OpenApiDrift> openApiDrifts,
    OpenApiDriftReport openApiDriftReport,
    Summary summary
) {
    public static final String SCHEMA_V2 = "2.0";

    public DriftReport {
        if (schemaVersion == null || schemaVersion.isBlank()) {
            schemaVersion = SCHEMA_V2;
        }
    }

    /** Backward-compatible constructor for schema v1 callers. */
    public DriftReport(
            List<OrphanedBinding> orphanedVaadinBindings,
            List<MissingUiFeature> missingUiForBackendFeatures,
            List<StructuralIssue> structuralIssues,
            List<SecurityAuthzDrift> securityAuthzDrifts,
            SecurityAuthzDriftReport securityAuthzDriftReport,
            List<OpenApiDrift> openApiDrifts,
            OpenApiDriftReport openApiDriftReport,
            Summary summary) {
        this(SCHEMA_V2, orphanedVaadinBindings, missingUiForBackendFeatures, structuralIssues,
                securityAuthzDrifts, securityAuthzDriftReport, openApiDrifts, openApiDriftReport, summary);
    }

    public String toSummary() {
        Summary s = summary == null ? new Summary(0,0,0,0,0,0,0,0,0,0,0,0,"") : summary;
        return "Drift Report (schema " + schemaVersion + "): " +
                s.getTotalOrphanedBindings() + " orphaned, " +
                s.getTotalMissingUiFeatures() + " missing UI, " +
                s.getTotalStructuralIssues() + " structural, " +
                s.getTotalSecurityAuthzDrifts() + " security, " +
                s.getTotalOpenApiDrifts() + " openapi";
    }
}
