package com.backendmcp.model;

import com.backendmcp.security.SecurityAuthzDrift;
import com.backendmcp.security.SecurityAuthzDriftReport;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class DriftReportTest {

    @Test
    void shouldCreateDriftReportWithAllLists() {
        OrphanedBinding binding = new OrphanedBinding("TextField", "property", "username", "HIGH");
        MissingUiFeature feature = new MissingUiFeature("UserController", "getUser", "/api/users", "UserDto");
        StructuralIssue issue = new StructuralIssue(StructuralIssueType.MISSING_BINDER, "View.java", "No binder");
        Summary summary = new Summary(1, 1, 1, 0, 7, 5, 3, 10, 2, 1, 3, 4, "2024-01-15T10:30:00Z");

        DriftReport report = new DriftReport(
                List.of(binding),
                List.of(feature),
                List.of(issue),
                List.of(),
                new SecurityAuthzDriftReport(List.of()),
                List.of(),
                OpenApiDriftReport.fromDrifts(List.of()),
                summary
        );

        assertThat(report.orphanedVaadinBindings()).hasSize(1);
        assertThat(report.orphanedVaadinBindings().get(0)).isEqualTo(binding);

        assertThat(report.missingUiForBackendFeatures()).hasSize(1);
        assertThat(report.missingUiForBackendFeatures().get(0)).isEqualTo(feature);

        assertThat(report.structuralIssues()).hasSize(1);
        assertThat(report.structuralIssues().get(0)).isEqualTo(issue);

        assertThat(report.securityAuthzDrifts()).isEmpty();
        assertThat(report.securityAuthzDriftReport()).isNotNull();
        assertThat(report.openApiDrifts()).isEmpty();
        assertThat(report.openApiDriftReport()).isNotNull();
        assertThat(report.summary()).isEqualTo(summary);
    }

    @Test
    void shouldCreateDriftReportWithEmptyLists() {
        Summary summary = new Summary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "2024-01-01T00:00:00Z");

        DriftReport report = new DriftReport(
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                new SecurityAuthzDriftReport(List.of()),
                List.of(),
                OpenApiDriftReport.fromDrifts(List.of()),
                summary
        );

        assertThat(report.orphanedVaadinBindings()).isEmpty();
        assertThat(report.missingUiForBackendFeatures()).isEmpty();
        assertThat(report.structuralIssues()).isEmpty();
        assertThat(report.securityAuthzDrifts()).isEmpty();
        assertThat(report.securityAuthzDriftReport()).isNotNull();
        assertThat(report.openApiDrifts()).isEmpty();
        assertThat(report.openApiDriftReport()).isNotNull();
        assertThat(report.summary()).isEqualTo(summary);
    }

    @Test
    void shouldCreateDriftReportWithMultipleItems() {
        OrphanedBinding b1 = new OrphanedBinding("TextField", "property", "field1", "HIGH");
        OrphanedBinding b2 = new OrphanedBinding("ComboBox", "item", "field2", "MEDIUM");
        OrphanedBinding b3 = new OrphanedBinding("DatePicker", "value", "field3", "LOW");

        MissingUiFeature f1 = new MissingUiFeature("Controller1", "method1", "/api/1", "Dto1");
        MissingUiFeature f2 = new MissingUiFeature("Controller2", "method2", "/api/2", "Dto2");

        StructuralIssue i1 = new StructuralIssue(StructuralIssueType.EMPTY_GRID, "View1.java", "Empty grid");
        StructuralIssue i2 = new StructuralIssue(StructuralIssueType.MISSING_ROUTE, "View2.java", "No route");
        StructuralIssue i3 = new StructuralIssue(StructuralIssueType.UNUSED_COMPONENT, "View3.java", "Unused");
        StructuralIssue i4 = new StructuralIssue(StructuralIssueType.MISSING_BINDER, "View4.java", "No binder");

        Summary summary = new Summary(3, 2, 4, 1, 7, 10, 5, 20, 3, 2, 4, 6, "2024-01-15T10:30:00Z");

        DriftReport report = new DriftReport(
                List.of(b1, b2, b3),
                List.of(f1, f2),
                List.of(i1, i2, i3, i4),
                List.of(),
                new SecurityAuthzDriftReport(List.of()),
                List.of(),
                OpenApiDriftReport.fromDrifts(List.of()),
                summary
        );

        assertThat(report.orphanedVaadinBindings()).hasSize(3);
        assertThat(report.missingUiForBackendFeatures()).hasSize(2);
        assertThat(report.structuralIssues()).hasSize(4);
        assertThat(report.securityAuthzDrifts()).isEmpty();
        assertThat(report.summary().getTotalOrphanedBindings()).isEqualTo(3);
        assertThat(report.summary().getTotalMissingUiFeatures()).isEqualTo(2);
        assertThat(report.summary().getTotalStructuralIssues()).isEqualTo(4);
        assertThat(report.summary().getTotalSecurityAuthzDrifts()).isEqualTo(1);
        assertThat(report.summary().getTotalOpenApiDrifts()).isEqualTo(7);
    }

    @Test
    void shouldHandleNullLists() {
        DriftReport report = new DriftReport(null, null, null, null, null, null, null, null);
        assertThat(report.orphanedVaadinBindings()).isNull();
        assertThat(report.missingUiForBackendFeatures()).isNull();
        assertThat(report.structuralIssues()).isNull();
        assertThat(report.securityAuthzDrifts()).isNull();
        assertThat(report.securityAuthzDriftReport()).isNull();
        assertThat(report.openApiDrifts()).isNull();
        assertThat(report.openApiDriftReport()).isNull();
        assertThat(report.summary()).isNull();
    }
}