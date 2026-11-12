package com.backendmcp.model;

import com.backendmcp.security.SecurityAuthzDrift;
import com.backendmcp.security.SecurityAuthzDriftReport;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class DriftReport {
    private final List<OrphanedBinding> orphanedVaadinBindings;
    private final List<MissingUiFeature> missingUiForBackendFeatures;
    private final List<StructuralIssue> structuralIssues;
    private final List<SecurityAuthzDrift> securityAuthzDrifts;
    private final SecurityAuthzDriftReport securityAuthzDriftReport;
    private final List<OpenApiDrift> openApiDrifts;
    private final OpenApiDriftReport openApiDriftReport;
    private final Summary summary;

    public DriftReport(List<OrphanedBinding> orphanedVaadinBindings,
                       List<MissingUiFeature> missingUiForBackendFeatures,
                       List<StructuralIssue> structuralIssues,
                       List<SecurityAuthzDrift> securityAuthzDrifts,
                       SecurityAuthzDriftReport securityAuthzDriftReport,
                       List<OpenApiDrift> openApiDrifts,
                       OpenApiDriftReport openApiDriftReport,
                       Summary summary) {
        this.orphanedVaadinBindings = orphanedVaadinBindings;
        this.missingUiForBackendFeatures = missingUiForBackendFeatures;
        this.structuralIssues = structuralIssues;
        this.securityAuthzDrifts = securityAuthzDrifts;
        this.securityAuthzDriftReport = securityAuthzDriftReport;
        this.openApiDrifts = openApiDrifts;
        this.openApiDriftReport = openApiDriftReport;
        this.summary = summary;
    }

    public List<OrphanedBinding> orphanedVaadinBindings() { return orphanedVaadinBindings; }
    public List<MissingUiFeature> missingUiForBackendFeatures() { return missingUiForBackendFeatures; }
    public List<StructuralIssue> structuralIssues() { return structuralIssues; }
    public List<SecurityAuthzDrift> securityAuthzDrifts() { return securityAuthzDrifts; }
    public SecurityAuthzDriftReport securityAuthzDriftReport() { return securityAuthzDriftReport; }
    public List<OpenApiDrift> openApiDrifts() { return openApiDrifts; }
    public OpenApiDriftReport openApiDriftReport() { return openApiDriftReport; }
    public Summary summary() { return summary; }
}