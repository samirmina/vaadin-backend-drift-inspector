package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class SecurityIntentReportTest {

    @Test
    void shouldCreateReportWithFindings() {
        SecurityFinding finding1 = new SecurityFinding(
                SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, "R1", "C1", "m1", "d1", "r1"
        );
        SecurityFinding finding2 = new SecurityFinding(
                SecurityCategory.CSRF, SecuritySeverity.MEDIUM, "R2", "C2", "m2", "d2", "r2"
        );

        SecurityIntentReport report = new SecurityIntentReport(List.of(finding1, finding2));

        assertThat(report.getFindings()).hasSize(2);
        assertThat(report.getTotalFindings()).isEqualTo(2);
        assertThat(report.getFindings()).containsExactly(finding1, finding2);
    }

    @Test
    void shouldCreateReportWithEmptyFindings() {
        SecurityIntentReport report = new SecurityIntentReport(List.of());

        assertThat(report.getFindings()).isEmpty();
        assertThat(report.getTotalFindings()).isZero();
    }

    @Test
    void shouldCountCriticalFindings() {
        SecurityFinding critical1 = new SecurityFinding(SecurityCategory.DATA_EXPOSURE, SecuritySeverity.CRITICAL, "R1", "C1", "m1", "d1", "r1");
        SecurityFinding critical2 = new SecurityFinding(SecurityCategory.SQL_INJECTION, SecuritySeverity.CRITICAL, "R2", "C2", "m2", "d2", "r2");
        SecurityFinding high = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, "R3", "C3", "m3", "d3", "r3");

        SecurityIntentReport report = new SecurityIntentReport(List.of(critical1, critical2, high));

        assertThat(report.getCriticalCount()).isEqualTo(2);
        assertThat(report.getHighCount()).isEqualTo(1);
        assertThat(report.getMediumCount()).isZero();
        assertThat(report.getLowCount()).isZero();
        assertThat(report.hasCriticalFindings()).isTrue();
    }

    @Test
    void shouldCountAllSeverities() {
        SecurityFinding critical = new SecurityFinding(SecurityCategory.DATA_EXPOSURE, SecuritySeverity.CRITICAL, "R1", "C1", "m1", "d1", "r1");
        SecurityFinding high = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, "R2", "C2", "m2", "d2", "r2");
        SecurityFinding medium = new SecurityFinding(SecurityCategory.CSRF, SecuritySeverity.MEDIUM, "R3", "C3", "m3", "d3", "r3");
        SecurityFinding low = new SecurityFinding(SecurityCategory.CORS, SecuritySeverity.LOW, "R4", "C4", "m4", "d4", "r4");
        SecurityFinding info = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.INFO, "R5", "C5", "m5", "d5", "r5");

        SecurityIntentReport report = new SecurityIntentReport(List.of(critical, high, medium, low, info));

        assertThat(report.getCriticalCount()).isEqualTo(1);
        assertThat(report.getHighCount()).isEqualTo(1);
        assertThat(report.getMediumCount()).isEqualTo(1);
        assertThat(report.getLowCount()).isEqualTo(1);
        assertThat(report.hasCriticalFindings()).isTrue();
    }

    @Test
    void shouldGroupByCategory() {
        SecurityFinding auth1 = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, "R1", "C1", "m1", "d1", "r1");
        SecurityFinding auth2 = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.MEDIUM, "R2", "C2", "m2", "d2", "r2");
        SecurityFinding csrf = new SecurityFinding(SecurityCategory.CSRF, SecuritySeverity.MEDIUM, "R3", "C3", "m3", "d3", "r3");
        SecurityFinding cors = new SecurityFinding(SecurityCategory.CORS, SecuritySeverity.LOW, "R4", "C4", "m4", "d4", "r4");

        SecurityIntentReport report = new SecurityIntentReport(List.of(auth1, auth2, csrf, cors));

        assertThat(report.getFindingsByCategory())
                .containsEntry(SecurityCategory.AUTHORIZATION, 2L)
                .containsEntry(SecurityCategory.CSRF, 1L)
                .containsEntry(SecurityCategory.CORS, 1L)
                .doesNotContainKey(SecurityCategory.SQL_INJECTION);
    }

    @Test
    void shouldGroupBySeverity() {
        SecurityFinding critical = new SecurityFinding(SecurityCategory.DATA_EXPOSURE, SecuritySeverity.CRITICAL, "R1", "C1", "m1", "d1", "r1");
        SecurityFinding high1 = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, "R2", "C2", "m2", "d2", "r2");
        SecurityFinding high2 = new SecurityFinding(SecurityCategory.SQL_INJECTION, SecuritySeverity.HIGH, "R3", "C3", "m3", "d3", "r3");
        SecurityFinding medium = new SecurityFinding(SecurityCategory.CSRF, SecuritySeverity.MEDIUM, "R4", "C4", "m4", "d4", "r4");

        SecurityIntentReport report = new SecurityIntentReport(List.of(critical, high1, high2, medium));

        assertThat(report.getFindingsBySeverity())
                .containsEntry(SecuritySeverity.CRITICAL, 1L)
                .containsEntry(SecuritySeverity.HIGH, 2L)
                .containsEntry(SecuritySeverity.MEDIUM, 1L)
                .doesNotContainKey(SecuritySeverity.LOW);
    }

    @Test
    void shouldGetCriticalFindings() {
        SecurityFinding critical = new SecurityFinding(SecurityCategory.DATA_EXPOSURE, SecuritySeverity.CRITICAL, "R1", "C1", "m1", "d1", "r1");
        SecurityFinding high = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, "R2", "C2", "m2", "d2", "r2");

        SecurityIntentReport report = new SecurityIntentReport(List.of(critical, high));

        List<SecurityFinding> criticalFindings = report.getCriticalFindings();

        assertThat(criticalFindings).hasSize(1);
        assertThat(criticalFindings.get(0)).isEqualTo(critical);
    }

    @Test
    void shouldHaveNoCriticalFindings() {
        SecurityFinding high = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, "R1", "C1", "m1", "d1", "r1");
        SecurityFinding medium = new SecurityFinding(SecurityCategory.CSRF, SecuritySeverity.MEDIUM, "R2", "C2", "m2", "d2", "r2");

        SecurityIntentReport report = new SecurityIntentReport(List.of(high, medium));

        assertThat(report.getCriticalCount()).isZero();
        assertThat(report.hasCriticalFindings()).isFalse();
        assertThat(report.getCriticalFindings()).isEmpty();
    }

    @Test
    void shouldHandleNullFindingsList() {
        SecurityIntentReport report = new SecurityIntentReport(null);

        assertThatThrownBy(() -> report.getTotalFindings())
                .isInstanceOf(NullPointerException.class);
    }
}