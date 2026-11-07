package com.backendmcp.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class DriftReport {
    private final List<OrphanedBinding> orphanedVaadinBindings;
    private final List<MissingUiFeature> missingUiForBackendFeatures;
    private final List<StructuralIssue> structuralIssues;
    private final Summary summary;

    public DriftReport(List<OrphanedBinding> orphanedVaadinBindings,
                       List<MissingUiFeature> missingUiForBackendFeatures,
                       List<StructuralIssue> structuralIssues,
                       Summary summary) {
        this.orphanedVaadinBindings = orphanedVaadinBindings;
        this.missingUiForBackendFeatures = missingUiForBackendFeatures;
        this.structuralIssues = structuralIssues;
        this.summary = summary;
    }

    public List<OrphanedBinding> orphanedVaadinBindings() { return orphanedVaadinBindings; }
    public List<MissingUiFeature> missingUiForBackendFeatures() { return missingUiForBackendFeatures; }
    public List<StructuralIssue> structuralIssues() { return structuralIssues; }
    public Summary summary() { return summary; }
}