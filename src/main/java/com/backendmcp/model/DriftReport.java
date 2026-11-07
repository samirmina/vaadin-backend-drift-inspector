package com.backendmcp.model;

import com.backendmcp.vaadin.NavigationReport;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record DriftReport(
    @JsonProperty("orphanedVaadinBindings") List<OrphanedBinding> orphanedVaadinBindings,
    @JsonProperty("missingUiForBackendFeatures") List<MissingUiFeature> missingUiForBackendFeatures,
    @JsonProperty("structuralIssues") List<StructuralIssue> structuralIssues,
    @JsonProperty("navigationReport") NavigationReport navigationReport,
    @JsonProperty("summary") Summary summary
) {}
