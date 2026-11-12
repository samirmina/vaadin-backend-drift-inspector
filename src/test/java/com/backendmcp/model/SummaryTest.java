package com.backendmcp.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class SummaryTest {

    @Test
    void shouldCreateSummaryWithAllFields() {
        Summary summary = new Summary(
                5, 3, 2, 1, 7, 10, 8, 15, 4, 2, 6, 12, "2024-01-15T10:30:00Z"
        );

        assertThat(summary.getTotalOrphanedBindings()).isEqualTo(5);
        assertThat(summary.getTotalMissingUiFeatures()).isEqualTo(3);
        assertThat(summary.getTotalStructuralIssues()).isEqualTo(2);
        assertThat(summary.getTotalSecurityAuthzDrifts()).isEqualTo(1);
        assertThat(summary.getTotalOpenApiDrifts()).isEqualTo(7);
        assertThat(summary.getTotalEndpoints()).isEqualTo(10);
        assertThat(summary.getTotalServiceMethods()).isEqualTo(8);
        assertThat(summary.getTotalEntityFields()).isEqualTo(15);
        assertThat(summary.getTotalDtos()).isEqualTo(4);
        assertThat(summary.getTotalEnums()).isEqualTo(2);
        assertThat(summary.getTotalVaadinPages()).isEqualTo(6);
        assertThat(summary.getTotalVaadinComponents()).isEqualTo(12);
        assertThat(summary.getScanTimestamp()).isEqualTo("2024-01-15T10:30:00Z");
    }

    @Test
    void shouldCreateSummaryWithZeroValues() {
        Summary summary = new Summary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "2024-01-01T00:00:00Z");

        assertThat(summary.getTotalOrphanedBindings()).isZero();
        assertThat(summary.getTotalMissingUiFeatures()).isZero();
        assertThat(summary.getTotalStructuralIssues()).isZero();
        assertThat(summary.getTotalSecurityAuthzDrifts()).isZero();
        assertThat(summary.getTotalOpenApiDrifts()).isZero();
        assertThat(summary.getTotalEndpoints()).isZero();
        assertThat(summary.getTotalServiceMethods()).isZero();
        assertThat(summary.getTotalEntityFields()).isZero();
        assertThat(summary.getTotalDtos()).isZero();
        assertThat(summary.getTotalEnums()).isZero();
        assertThat(summary.getTotalVaadinPages()).isZero();
        assertThat(summary.getTotalVaadinComponents()).isZero();
        assertThat(summary.getScanTimestamp()).isEqualTo("2024-01-01T00:00:00Z");
    }

    @Test
    void shouldCreateSummaryWithLargeValues() {
        Summary summary = new Summary(
                Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                "2024-12-31T23:59:59Z"
        );

        assertThat(summary.getTotalOrphanedBindings()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalMissingUiFeatures()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalStructuralIssues()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalSecurityAuthzDrifts()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalOpenApiDrifts()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalEndpoints()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalServiceMethods()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalEntityFields()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalDtos()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalEnums()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalVaadinPages()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getTotalVaadinComponents()).isEqualTo(Integer.MAX_VALUE);
        assertThat(summary.getScanTimestamp()).isEqualTo("2024-12-31T23:59:59Z");
    }

    @Test
    void shouldHaveCorrectToString() {
        Summary summary = new Summary(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, "test-timestamp");
        String toString = summary.toString();

        assertThat(toString).contains("totalOrphanedBindings=1");
        assertThat(toString).contains("totalMissingUiFeatures=2");
        assertThat(toString).contains("totalStructuralIssues=3");
        assertThat(toString).contains("totalSecurityAuthzDrifts=4");
        assertThat(toString).contains("totalOpenApiDrifts=5");
        assertThat(toString).contains("totalEndpoints=6");
        assertThat(toString).contains("totalServiceMethods=7");
        assertThat(toString).contains("totalEntityFields=8");
        assertThat(toString).contains("totalDtos=9");
        assertThat(toString).contains("totalEnums=10");
        assertThat(toString).contains("totalVaadinPages=11");
        assertThat(toString).contains("totalVaadinComponents=12");
        assertThat(toString).contains("scanTimestamp='test-timestamp'");
    }
}