package com.backendmcp.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class Summary {
    private final int totalOrphanedBindings;
    private final int totalMissingUiFeatures;
    private final int totalStructuralIssues;
    private final int totalSecurityAuthzDrifts;
    private final int totalOpenApiDrifts;
    private final int totalEndpoints;
    private final int totalServiceMethods;
    private final int totalEntityFields;
    private final int totalDtos;
    private final int totalEnums;
    private final int totalVaadinPages;
    private final int totalVaadinComponents;
    private final String scanTimestamp;

    public Summary(int totalOrphanedBindings, int totalMissingUiFeatures, int totalStructuralIssues, int totalSecurityAuthzDrifts,
                   int totalOpenApiDrifts,
                   int totalEndpoints, int totalServiceMethods, int totalEntityFields,
                   int totalDtos, int totalEnums, int totalVaadinPages, int totalVaadinComponents,
                   String scanTimestamp) {
        this.totalOrphanedBindings = totalOrphanedBindings;
        this.totalMissingUiFeatures = totalMissingUiFeatures;
        this.totalStructuralIssues = totalStructuralIssues;
        this.totalSecurityAuthzDrifts = totalSecurityAuthzDrifts;
        this.totalOpenApiDrifts = totalOpenApiDrifts;
        this.totalEndpoints = totalEndpoints;
        this.totalServiceMethods = totalServiceMethods;
        this.totalEntityFields = totalEntityFields;
        this.totalDtos = totalDtos;
        this.totalEnums = totalEnums;
        this.totalVaadinPages = totalVaadinPages;
        this.totalVaadinComponents = totalVaadinComponents;
        this.scanTimestamp = scanTimestamp;
    }

    public int getTotalOrphanedBindings() { return totalOrphanedBindings; }
    public int getTotalMissingUiFeatures() { return totalMissingUiFeatures; }
    public int getTotalStructuralIssues() { return totalStructuralIssues; }
    public int getTotalSecurityAuthzDrifts() { return totalSecurityAuthzDrifts; }
    public int getTotalOpenApiDrifts() { return totalOpenApiDrifts; }
    public int getTotalEndpoints() { return totalEndpoints; }
    public int getTotalServiceMethods() { return totalServiceMethods; }
    public int getTotalEntityFields() { return totalEntityFields; }
    public int getTotalDtos() { return totalDtos; }
    public int getTotalEnums() { return totalEnums; }
    public int getTotalVaadinPages() { return totalVaadinPages; }
    public int getTotalVaadinComponents() { return totalVaadinComponents; }
    public String getScanTimestamp() { return scanTimestamp; }

    @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    @Override
    public String toString() {
        return "Summary[" +
                "totalOrphanedBindings=" + totalOrphanedBindings +
                ", totalMissingUiFeatures=" + totalMissingUiFeatures +
                ", totalStructuralIssues=" + totalStructuralIssues +
                ", totalSecurityAuthzDrifts=" + totalSecurityAuthzDrifts +
                ", totalOpenApiDrifts=" + totalOpenApiDrifts +
                ", totalEndpoints=" + totalEndpoints +
                ", totalServiceMethods=" + totalServiceMethods +
                ", totalEntityFields=" + totalEntityFields +
                ", totalDtos=" + totalDtos +
                ", totalEnums=" + totalEnums +
                ", totalVaadinPages=" + totalVaadinPages +
                ", totalVaadinComponents=" + totalVaadinComponents +
                ", scanTimestamp='" + scanTimestamp + "\']";
    }
}