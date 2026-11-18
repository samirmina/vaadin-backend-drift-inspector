package com.backendmcp.dto;

import java.time.Instant;
import java.util.UUID;
import java.util.Objects;

/**
 * Data transfer object for drift analysis reports. Used to expose drift report
 * data through REST API responses without exposing JPA entity internals.
 */
public class DriftReportDto {

    private UUID id;
    private String backendRoot;
    private String vaadinRoot;
    private Integer orphanedBindingsCount;
    private Integer missingUiFeaturesCount;
    private Integer structuralIssuesCount;
    private Integer securityDriftsCount;
    private Integer openApiDriftsCount;
    private Integer totalEndpoints;
    private Integer totalVaadinPages;
    private Instant scanTimestamp;
    private Instant createdAt;
    private Instant updatedAt;

    public DriftReportDto() {}

    public DriftReportDto(UUID id, String backendRoot, String vaadinRoot,
                          Integer orphanedBindingsCount, Integer missingUiFeaturesCount,
                          Integer structuralIssuesCount, Integer securityDriftsCount,
                          Integer openApiDriftsCount, Integer totalEndpoints,
                          Integer totalVaadinPages, Instant scanTimestamp,
                          Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.backendRoot = backendRoot;
        this.vaadinRoot = vaadinRoot;
        this.orphanedBindingsCount = orphanedBindingsCount;
        this.missingUiFeaturesCount = missingUiFeaturesCount;
        this.structuralIssuesCount = structuralIssuesCount;
        this.securityDriftsCount = securityDriftsCount;
        this.openApiDriftsCount = openApiDriftsCount;
        this.totalEndpoints = totalEndpoints;
        this.totalVaadinPages = totalVaadinPages;
        this.scanTimestamp = scanTimestamp;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getBackendRoot() { return backendRoot; }
    public void setBackendRoot(String backendRoot) { this.backendRoot = backendRoot; }

    public String getVaadinRoot() { return vaadinRoot; }
    public void setVaadinRoot(String vaadinRoot) { this.vaadinRoot = vaadinRoot; }

    public Integer getOrphanedBindingsCount() { return orphanedBindingsCount; }
    public void setOrphanedBindingsCount(Integer orphanedBindingsCount) { this.orphanedBindingsCount = orphanedBindingsCount; }

    public Integer getMissingUiFeaturesCount() { return missingUiFeaturesCount; }
    public void setMissingUiFeaturesCount(Integer missingUiFeaturesCount) { this.missingUiFeaturesCount = missingUiFeaturesCount; }

    public Integer getStructuralIssuesCount() { return structuralIssuesCount; }
    public void setStructuralIssuesCount(Integer structuralIssuesCount) { this.structuralIssuesCount = structuralIssuesCount; }

    public Integer getSecurityDriftsCount() { return securityDriftsCount; }
    public void setSecurityDriftsCount(Integer securityDriftsCount) { this.securityDriftsCount = securityDriftsCount; }

    public Integer getOpenApiDriftsCount() { return openApiDriftsCount; }
    public void setOpenApiDriftsCount(Integer openApiDriftsCount) { this.openApiDriftsCount = openApiDriftsCount; }

    public Integer getTotalEndpoints() { return totalEndpoints; }
    public void setTotalEndpoints(Integer totalEndpoints) { this.totalEndpoints = totalEndpoints; }

    public Integer getTotalVaadinPages() { return totalVaadinPages; }
    public void setTotalVaadinPages(Integer totalVaadinPages) { this.totalVaadinPages = totalVaadinPages; }

    public Instant getScanTimestamp() { return scanTimestamp; }
    public void setScanTimestamp(Instant scanTimestamp) { this.scanTimestamp = scanTimestamp; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DriftReportDto)) return false;
        DriftReportDto that = (DriftReportDto) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "DriftReportDto{" +
                "id=" + id +
                ", backendRoot='" + backendRoot + '\'' +
                ", vaadinRoot='" + vaadinRoot + '\'' +
                ", orphanedBindingsCount=" + orphanedBindingsCount +
                ", missingUiFeaturesCount=" + missingUiFeaturesCount +
                ", structuralIssuesCount=" + structuralIssuesCount +
                ", securityDriftsCount=" + securityDriftsCount +
                ", openApiDriftsCount=" + openApiDriftsCount +
                ", totalEndpoints=" + totalEndpoints +
                ", totalVaadinPages=" + totalVaadinPages +
                ", scanTimestamp=" + scanTimestamp +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
