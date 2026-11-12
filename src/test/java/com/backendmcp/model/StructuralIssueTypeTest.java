package com.backendmcp.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class StructuralIssueTypeTest {

    @Test
    void shouldHaveAllEnumValues() {
        StructuralIssueType[] values = StructuralIssueType.values();

        assertThat(values).hasSize(4);
        assertThat(values).containsExactly(
                StructuralIssueType.EMPTY_GRID,
                StructuralIssueType.MISSING_BINDER,
                StructuralIssueType.UNUSED_COMPONENT,
                StructuralIssueType.MISSING_ROUTE
        );
    }

    @Test
    void shouldGetValueByName() {
        StructuralIssueType emptyGrid = StructuralIssueType.valueOf("EMPTY_GRID");
        StructuralIssueType missingBinder = StructuralIssueType.valueOf("MISSING_BINDER");
        StructuralIssueType unusedComponent = StructuralIssueType.valueOf("UNUSED_COMPONENT");
        StructuralIssueType missingRoute = StructuralIssueType.valueOf("MISSING_ROUTE");

        assertThat(emptyGrid).isEqualTo(StructuralIssueType.EMPTY_GRID);
        assertThat(missingBinder).isEqualTo(StructuralIssueType.MISSING_BINDER);
        assertThat(unusedComponent).isEqualTo(StructuralIssueType.UNUSED_COMPONENT);
        assertThat(missingRoute).isEqualTo(StructuralIssueType.MISSING_ROUTE);
    }

    @Test
    void shouldThrowExceptionForInvalidName() {
        assertThatThrownBy(() -> StructuralIssueType.valueOf("INVALID"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldHaveCorrectOrdinal() {
        assertThat(StructuralIssueType.EMPTY_GRID.ordinal()).isEqualTo(0);
        assertThat(StructuralIssueType.MISSING_BINDER.ordinal()).isEqualTo(1);
        assertThat(StructuralIssueType.UNUSED_COMPONENT.ordinal()).isEqualTo(2);
        assertThat(StructuralIssueType.MISSING_ROUTE.ordinal()).isEqualTo(3);
    }

    @Test
    void shouldHaveCorrectToString() {
        assertThat(StructuralIssueType.EMPTY_GRID.toString()).isEqualTo("EMPTY_GRID");
        assertThat(StructuralIssueType.MISSING_BINDER.toString()).isEqualTo("MISSING_BINDER");
        assertThat(StructuralIssueType.UNUSED_COMPONENT.toString()).isEqualTo("UNUSED_COMPONENT");
        assertThat(StructuralIssueType.MISSING_ROUTE.toString()).isEqualTo("MISSING_ROUTE");
    }
}