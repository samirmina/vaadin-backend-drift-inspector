package com.backendmcp.verification;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VerificationIssueTest {

    @Test
    void constructor_createsIssueWithAllFields() {
        VerificationIssue issue = new VerificationIssue(
            VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT,
            "Backend endpoint has no corresponding Vaadin view",
            "/api/users",
            "GET /api/users",
            VerificationIssue.Severity.HIGH
        );

        assertThat(issue.type()).isEqualTo(VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT);
        assertThat(issue.message()).isEqualTo("Backend endpoint has no corresponding Vaadin view");
        assertThat(issue.location()).isEqualTo("/api/users");
        assertThat(issue.details()).isEqualTo("GET /api/users");
        assertThat(issue.severity()).isEqualTo(VerificationIssue.Severity.HIGH);
    }

    @Test
    void toString_includesAllFields() {
        VerificationIssue issue = new VerificationIssue(
            VerificationIssue.Type.SECURITY_MISMATCH,
            "Backend endpoint secured but frontend view missing security annotations",
            "/api/admin",
            "GET /api/admin vs AdminView",
            VerificationIssue.Severity.HIGH
        );

        String str = issue.toString();

        assertThat(str).contains("[HIGH]");
        assertThat(str).contains("SECURITY_MISMATCH");
        assertThat(str).contains("/api/admin");
        assertThat(str).contains("Backend endpoint secured but frontend view missing security annotations");
        assertThat(str).contains("GET /api/admin vs AdminView");
    }

    @Test
    void allTypes_areAccessible() {
        assertThat(VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT).isNotNull();
        assertThat(VerificationIssue.Type.MISSING_ENDPOINT_FOR_VIEW).isNotNull();
        assertThat(VerificationIssue.Type.NAVIGATION_TARGET_MISSING).isNotNull();
        assertThat(VerificationIssue.Type.SECURITY_MISMATCH).isNotNull();
        assertThat(VerificationIssue.Type.ROLE_MISMATCH).isNotNull();
        assertThat(VerificationIssue.Type.PATH_VARIABLE_MISMATCH).isNotNull();
        assertThat(VerificationIssue.Type.PARAMETER_MISMATCH).isNotNull();
        assertThat(VerificationIssue.Type.RETURN_TYPE_MISMATCH).isNotNull();
    }

    @Test
    void allSeverities_areAccessible() {
        assertThat(VerificationIssue.Severity.CRITICAL).isNotNull();
        assertThat(VerificationIssue.Severity.HIGH).isNotNull();
        assertThat(VerificationIssue.Severity.MEDIUM).isNotNull();
        assertThat(VerificationIssue.Severity.LOW).isNotNull();
    }

    @Test
    void severity_order_isCorrect() {
        // Enum ordinals: CRITICAL=0, HIGH=1, MEDIUM=2, LOW=3
        // Lower ordinal = more severe
        assertThat(VerificationIssue.Severity.CRITICAL.compareTo(VerificationIssue.Severity.HIGH)).isNegative();
        assertThat(VerificationIssue.Severity.HIGH.compareTo(VerificationIssue.Severity.MEDIUM)).isNegative();
        assertThat(VerificationIssue.Severity.MEDIUM.compareTo(VerificationIssue.Severity.LOW)).isNegative();
    }
}