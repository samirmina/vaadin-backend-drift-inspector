package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class SecurityFindingTest {

    @Test
    void shouldCreateSecurityFindingWithAllFields() {
        SecurityFinding finding = new SecurityFinding(
                SecurityCategory.AUTHORIZATION,
                SecuritySeverity.HIGH,
                "MISSING_AUTHORIZATION",
                "UserController",
                "getUser",
                "Endpoint GET /api/users/{id} is missing @PreAuthorize annotation",
                "Add @PreAuthorize(\"hasRole('USER')\") or similar authorization check"
        );

        assertThat(finding.getCategory()).isEqualTo(SecurityCategory.AUTHORIZATION);
        assertThat(finding.getSeverity()).isEqualTo(SecuritySeverity.HIGH);
        assertThat(finding.getRuleId()).isEqualTo("MISSING_AUTHORIZATION");
        assertThat(finding.getClassName()).isEqualTo("UserController");
        assertThat(finding.getMethodName()).isEqualTo("getUser");
        assertThat(finding.getDescription()).isEqualTo("Endpoint GET /api/users/{id} is missing @PreAuthorize annotation");
        assertThat(finding.getRecommendation()).isEqualTo("Add @PreAuthorize(\"hasRole('USER')\") or similar authorization check");
    }

    @Test
    void shouldCreateSecurityFindingForEachCategory() {
        SecurityFinding auth = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, "R1", "C", "m", "d", "r");
        SecurityFinding csrf = new SecurityFinding(SecurityCategory.CSRF, SecuritySeverity.MEDIUM, "R2", "C", "m", "d", "r");
        SecurityFinding cors = new SecurityFinding(SecurityCategory.CORS, SecuritySeverity.LOW, "R3", "C", "m", "d", "r");
        SecurityFinding sql = new SecurityFinding(SecurityCategory.SQL_INJECTION, SecuritySeverity.HIGH, "R4", "C", "m", "d", "r");
        SecurityFinding data = new SecurityFinding(SecurityCategory.DATA_EXPOSURE, SecuritySeverity.CRITICAL, "R5", "C", "m", "d", "r");
        SecurityFinding authn = new SecurityFinding(SecurityCategory.AUTHENTICATION, SecuritySeverity.HIGH, "R6", "C", "m", "d", "r");
        SecurityFinding crypto = new SecurityFinding(SecurityCategory.ENCRYPTION, SecuritySeverity.HIGH, "R7", "C", "m", "d", "r");
        SecurityFinding deser = new SecurityFinding(SecurityCategory.DESERIALIZATION, SecuritySeverity.HIGH, "R8", "C", "m", "d", "r");

        assertThat(auth.getCategory()).isEqualTo(SecurityCategory.AUTHORIZATION);
        assertThat(csrf.getCategory()).isEqualTo(SecurityCategory.CSRF);
        assertThat(cors.getCategory()).isEqualTo(SecurityCategory.CORS);
        assertThat(sql.getCategory()).isEqualTo(SecurityCategory.SQL_INJECTION);
        assertThat(data.getCategory()).isEqualTo(SecurityCategory.DATA_EXPOSURE);
        assertThat(authn.getCategory()).isEqualTo(SecurityCategory.AUTHENTICATION);
        assertThat(crypto.getCategory()).isEqualTo(SecurityCategory.ENCRYPTION);
        assertThat(deser.getCategory()).isEqualTo(SecurityCategory.DESERIALIZATION);
    }

    @Test
    void shouldCreateSecurityFindingForEachSeverity() {
        SecurityFinding critical = new SecurityFinding(SecurityCategory.DATA_EXPOSURE, SecuritySeverity.CRITICAL, "R1", "C", "m", "d", "r");
        SecurityFinding high = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, "R2", "C", "m", "d", "r");
        SecurityFinding medium = new SecurityFinding(SecurityCategory.CSRF, SecuritySeverity.MEDIUM, "R3", "C", "m", "d", "r");
        SecurityFinding low = new SecurityFinding(SecurityCategory.CORS, SecuritySeverity.LOW, "R4", "C", "m", "d", "r");
        SecurityFinding info = new SecurityFinding(SecurityCategory.AUTHORIZATION, SecuritySeverity.INFO, "R5", "C", "m", "d", "r");

        assertThat(critical.getSeverity()).isEqualTo(SecuritySeverity.CRITICAL);
        assertThat(high.getSeverity()).isEqualTo(SecuritySeverity.HIGH);
        assertThat(medium.getSeverity()).isEqualTo(SecuritySeverity.MEDIUM);
        assertThat(low.getSeverity()).isEqualTo(SecuritySeverity.LOW);
        assertThat(info.getSeverity()).isEqualTo(SecuritySeverity.INFO);
    }

    @Test
    void shouldHandleEmptyStrings() {
        SecurityFinding finding = new SecurityFinding(
                SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, "", "", "", "", ""
        );

        assertThat(finding.getRuleId()).isEmpty();
        assertThat(finding.getClassName()).isEmpty();
        assertThat(finding.getMethodName()).isEmpty();
        assertThat(finding.getDescription()).isEmpty();
        assertThat(finding.getRecommendation()).isEmpty();
    }

    @Test
    void shouldHandleNullValues() {
        SecurityFinding finding = new SecurityFinding(
                SecurityCategory.AUTHORIZATION, SecuritySeverity.HIGH, null, null, null, null, null
        );

        assertThat(finding.getRuleId()).isNull();
        assertThat(finding.getClassName()).isNull();
        assertThat(finding.getMethodName()).isNull();
        assertThat(finding.getDescription()).isNull();
        assertThat(finding.getRecommendation()).isNull();
    }

    @Test
    void shouldHandleSpecialCharacters() {
        SecurityFinding finding = new SecurityFinding(
                SecurityCategory.SQL_INJECTION,
                SecuritySeverity.HIGH,
                "RULE_1",
                "com.example.UserController",
                "getUserById",
                "Potential SQL injection in method 'getUserById' with query: SELECT * FROM users WHERE id = ?",
                "Use parameterized queries: @Query(\"SELECT u FROM User u WHERE u.id = :id\")"
        );

        assertThat(finding.getRuleId()).isEqualTo("RULE_1");
        assertThat(finding.getDescription()).contains("SELECT * FROM users");
        assertThat(finding.getRecommendation()).contains("parameterized queries");
    }
}