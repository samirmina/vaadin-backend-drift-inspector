package com.backendmcp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Persisted drift analysis report. Stores the results of a drift detection run
 * between a Spring Boot backend and a Vaadin frontend.
 */
@Entity
@Table(name = "drift_reports")
@EntityListeners(AuditingEntityListener.class)
public class DriftReportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "backend_root", nullable = false)
    private String backendRoot;

    @Column(name = "vaadin_root", nullable = false)
    private String vaadinRoot;

    @Column(name = "orphaned_bindings_count", nullable = false)
    private Integer orphanedBindingsCount = 0;

    @Column(name = "missing_ui_features_count", nullable = false)
    private Integer missingUiFeaturesCount = 0;

    @Column(name = "structural_issues_count", nullable = false)
    private Integer structuralIssuesCount = 0;

    @Column(name = "security_drifts_count", nullable = false)
    private Integer securityDriftsCount = 0;

    @Column(name = "openapi_drifts_count", nullable = false)
    private Integer openApiDriftsCount = 0;

    @Column(name = "schema_version", nullable = false)
    private String schemaVersion = "2.0";

    @Column(name = "total_endpoints", nullable = false)
    private Integer totalEndpoints = 0;

    @Column(name = "total_vaadin_pages", nullable = false)
    private Integer totalVaadinPages = 0;

    @Column(name = "scan_timestamp", nullable = false)
    private Instant scanTimestamp;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private Instant updatedAt;

    public DriftReportEntity() {}

    public DriftReportEntity(String backendRoot, String vaadinRoot) {
        this.backendRoot = backendRoot;
        this.vaadinRoot = vaadinRoot;
        this.scanTimestamp = Instant.now();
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

    public String getSchemaVersion() { return schemaVersion; }
    public void setSchemaVersion(String schemaVersion) { this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion; }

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
        if (!(o instanceof DriftReportEntity)) return false;
        DriftReportEntity that = (DriftReportEntity) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
