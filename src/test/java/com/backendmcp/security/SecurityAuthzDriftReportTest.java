package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class SecurityAuthzDriftReportTest {

    @Test
    void shouldCreateReportWithCounts() {
        List<SecurityAuthzDrift> drifts = List.of(
            new SecurityAuthzDrift("CRITICAL_DRIFT", "CRITICAL", "loc1", "desc1", "rec1", "spr1", "vaa1", Map.of()),
            new SecurityAuthzDrift("HIGH_DRIFT", "HIGH", "loc2", "desc2", "rec2", "spr2", "vaa2", Map.of()),
            new SecurityAuthzDrift("MEDIUM_DRIFT", "MEDIUM", "loc3", "desc3", "rec3", "spr3", "vaa3", Map.of()),
            new SecurityAuthzDrift("LOW_DRIFT", "LOW", "loc4", "desc4", "rec4", "spr4", "vaa4", Map.of()),
            new SecurityAuthzDrift("INFO_DRIFT", "INFO", "loc5", "desc5", "rec5", "spr5", "vaa5", Map.of())
        );

        SecurityAuthzDriftReport report = new SecurityAuthzDriftReport(drifts);

        assertThat(report.drifts()).hasSize(5);
        assertThat(report.totalDrifts()).isEqualTo(5);
        assertThat(report.criticalCount()).isEqualTo(1);
        assertThat(report.highCount()).isEqualTo(1);
        assertThat(report.mediumCount()).isEqualTo(1);
        assertThat(report.lowCount()).isEqualTo(1);
        assertThat(report.infoCount()).isEqualTo(1);
    }

    @Test
    void shouldCreateEmptyReport() {
        SecurityAuthzDriftReport report = new SecurityAuthzDriftReport(List.of());

        assertThat(report.drifts()).isEmpty();
        assertThat(report.totalDrifts()).isZero();
        assertThat(report.criticalCount()).isZero();
        assertThat(report.highCount()).isZero();
        assertThat(report.mediumCount()).isZero();
        assertThat(report.lowCount()).isZero();
        assertThat(report.infoCount()).isZero();
    }

    @Test
    void shouldDetectCriticalDrifts() {
        List<SecurityAuthzDrift> drifts = List.of(
            new SecurityAuthzDrift("CRITICAL_DRIFT", "CRITICAL", "loc1", "desc1", "rec1", "spr1", "vaa1", Map.of())
        );
        SecurityAuthzDriftReport report = new SecurityAuthzDriftReport(drifts);

        assertThat(report.hasCriticalDrifts()).isTrue();
        assertThat(report.hasHighDrifts()).isFalse();
    }

    @Test
    void shouldDetectHighDrifts() {
        List<SecurityAuthzDrift> drifts = List.of(
            new SecurityAuthzDrift("HIGH_DRIFT", "HIGH", "loc1", "desc1", "rec1", "spr1", "vaa1", Map.of())
        );
        SecurityAuthzDriftReport report = new SecurityAuthzDriftReport(drifts);

        assertThat(report.hasCriticalDrifts()).isFalse();
        assertThat(report.hasHighDrifts()).isTrue();
    }
}