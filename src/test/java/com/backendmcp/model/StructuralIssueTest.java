package com.backendmcp.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class StructuralIssueTest {

    @Test
    void shouldCreateStructuralIssueWithAllFields() {
        StructuralIssue issue = new StructuralIssue(
                StructuralIssueType.MISSING_BINDER,
                "MyView.java:42",
                "Field 'username' is not bound to any backend property"
        );

        assertThat(issue.getType()).isEqualTo(StructuralIssueType.MISSING_BINDER);
        assertThat(issue.getLocation()).isEqualTo("MyView.java:42");
        assertThat(issue.getDescription()).isEqualTo("Field 'username' is not bound to any backend property");
    }

    @Test
    void shouldCreateStructuralIssueForEachType() {
        StructuralIssue emptyGrid = new StructuralIssue(StructuralIssueType.EMPTY_GRID, "GridView.java", "Grid has no columns");
        StructuralIssue missingBinder = new StructuralIssue(StructuralIssueType.MISSING_BINDER, "FormView.java", "No binder configured");
        StructuralIssue unusedComponent = new StructuralIssue(StructuralIssueType.UNUSED_COMPONENT, "DashboardView.java", "Button not used");
        StructuralIssue missingRoute = new StructuralIssue(StructuralIssueType.MISSING_ROUTE, "PageView.java", "No @Route annotation");

        assertThat(emptyGrid.getType()).isEqualTo(StructuralIssueType.EMPTY_GRID);
        assertThat(missingBinder.getType()).isEqualTo(StructuralIssueType.MISSING_BINDER);
        assertThat(unusedComponent.getType()).isEqualTo(StructuralIssueType.UNUSED_COMPONENT);
        assertThat(missingRoute.getType()).isEqualTo(StructuralIssueType.MISSING_ROUTE);
    }

    @Test
    void shouldHandleEmptyStrings() {
        StructuralIssue issue = new StructuralIssue(StructuralIssueType.EMPTY_GRID, "", "");
        assertThat(issue.getLocation()).isEmpty();
        assertThat(issue.getDescription()).isEmpty();
    }

    @Test
    void shouldHandleNullValues() {
        StructuralIssue issue = new StructuralIssue(StructuralIssueType.MISSING_BINDER, null, null);
        assertThat(issue.getLocation()).isNull();
        assertThat(issue.getDescription()).isNull();
    }
}