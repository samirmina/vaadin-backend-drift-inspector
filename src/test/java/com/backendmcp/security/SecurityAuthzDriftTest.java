package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class SecurityAuthzDriftTest {

    @Test
    void shouldCreateDriftWithAllFields() {
        SecurityAuthzDrift drift = new SecurityAuthzDrift(
            "ROLE_MISMATCH",
            "HIGH",
            "AdminView",
            "Roles don't match",
            "Align roles",
            "@PreAuthorize: hasRole('ADMIN')",
            "RolesAllowed: ADMIN",
            Map.of("springRoles", "ADMIN,USER", "vaadinRoles", "ADMIN")
        );

        assertThat(drift.type()).isEqualTo("ROLE_MISMATCH");
        assertThat(drift.severity()).isEqualTo("HIGH");
        assertThat(drift.location()).isEqualTo("AdminView");
        assertThat(drift.description()).isEqualTo("Roles don't match");
        assertThat(drift.recommendation()).isEqualTo("Align roles");
        assertThat(drift.springSecurityExpression()).isEqualTo("@PreAuthorize: hasRole('ADMIN')");
        assertThat(drift.vaadinSecurityAnnotation()).isEqualTo("RolesAllowed: ADMIN");
        assertThat(drift.details()).containsEntry("springRoles", "ADMIN,USER");
    }

    @Test
    void shouldCreateDriftWithNullOptionalFields() {
        SecurityAuthzDrift drift = new SecurityAuthzDrift(
            "MISSING_VAADIN_SECURITY",
            "MEDIUM",
            "Controller.method",
            "Missing Vaadin security",
            "Add @RolesAllowed",
            "@PreAuthorize: hasRole('USER')",
            null,
            Map.of()
        );

        assertThat(drift.vaadinSecurityAnnotation()).isNull();
        assertThat(drift.details()).isEmpty();
    }

    @Test
    void shouldHaveAllDriftTypes() {
        assertThat(SecurityAuthzDrift.DriftType.values()).hasSize(9);
        assertThat(SecurityAuthzDrift.DriftType.MISSING_VAADIN_SECURITY).isNotNull();
        assertThat(SecurityAuthzDrift.DriftType.MISSING_SPRING_SECURITY).isNotNull();
        assertThat(SecurityAuthzDrift.DriftType.ROLE_MISMATCH).isNotNull();
        assertThat(SecurityAuthzDrift.DriftType.SPEL_UNRESOLVABLE).isNotNull();
        assertThat(SecurityAuthzDrift.DriftType.ANONYMOUS_ALLOWED_MISMATCH).isNotNull();
        assertThat(SecurityAuthzDrift.DriftType.PERMIT_ALL_MISMATCH).isNotNull();
        assertThat(SecurityAuthzDrift.DriftType.SECURED_VS_ROLES_ALLOWED_MISMATCH).isNotNull();
        assertThat(SecurityAuthzDrift.DriftType.PRE_AUTHORIZE_WITHOUT_VAADIN_COUNTERPART).isNotNull();
        assertThat(SecurityAuthzDrift.DriftType.VAADIN_ROLES_WITHOUT_SPRING_COUNTERPART).isNotNull();
    }

    @Test
    void shouldHaveAllSeverities() {
        assertThat(SecurityAuthzDrift.Severity.values()).hasSize(5);
        assertThat(SecurityAuthzDrift.Severity.CRITICAL).isNotNull();
        assertThat(SecurityAuthzDrift.Severity.HIGH).isNotNull();
        assertThat(SecurityAuthzDrift.Severity.MEDIUM).isNotNull();
        assertThat(SecurityAuthzDrift.Severity.LOW).isNotNull();
        assertThat(SecurityAuthzDrift.Severity.INFO).isNotNull();
    }
}