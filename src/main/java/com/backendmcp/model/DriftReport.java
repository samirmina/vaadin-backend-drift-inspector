package com.backendmcp.model;

import com.backendmcp.security.SecurityAuthzDrift;
import com.backendmcp.security.SecurityAuthzDriftReport;
import java.util.List;

/**
 * Drift analysis report — the in-memory result of comparing a Spring Boot backend
 * against a Vaadin frontend. Used by the MCP analyze_drift tool.
 */
public record DriftReport(
    List<OrphanedBinding> orphanedVaadinBindings,
    List<MissingUiFeature> missingUiForBackendFeatures,
    List<StructuralIssue> structuralIssues,
    List<SecurityAuthzDrift> securityAuthzDrifts,
    SecurityAuthzDriftReport securityAuthzDriftReport,
    List<OpenApiDrift> openApiDrifts,
    OpenApiDriftReport openApiDriftReport,
    Summary summary
) {}
