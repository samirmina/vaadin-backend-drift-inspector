package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class SecurityCategoryTest {

    @Test
    void shouldHaveAllEnumValues() {
        SecurityCategory[] values = SecurityCategory.values();

        assertThat(values).hasSize(8);
        assertThat(values).containsExactly(
                SecurityCategory.AUTHORIZATION,
                SecurityCategory.CSRF,
                SecurityCategory.CORS,
                SecurityCategory.SQL_INJECTION,
                SecurityCategory.DATA_EXPOSURE,
                SecurityCategory.AUTHENTICATION,
                SecurityCategory.ENCRYPTION,
                SecurityCategory.DESERIALIZATION
        );
    }

    @Test
    void shouldGetValueByName() {
        assertThat(SecurityCategory.valueOf("AUTHORIZATION")).isEqualTo(SecurityCategory.AUTHORIZATION);
        assertThat(SecurityCategory.valueOf("CSRF")).isEqualTo(SecurityCategory.CSRF);
        assertThat(SecurityCategory.valueOf("CORS")).isEqualTo(SecurityCategory.CORS);
        assertThat(SecurityCategory.valueOf("SQL_INJECTION")).isEqualTo(SecurityCategory.SQL_INJECTION);
        assertThat(SecurityCategory.valueOf("DATA_EXPOSURE")).isEqualTo(SecurityCategory.DATA_EXPOSURE);
        assertThat(SecurityCategory.valueOf("AUTHENTICATION")).isEqualTo(SecurityCategory.AUTHENTICATION);
        assertThat(SecurityCategory.valueOf("ENCRYPTION")).isEqualTo(SecurityCategory.ENCRYPTION);
        assertThat(SecurityCategory.valueOf("DESERIALIZATION")).isEqualTo(SecurityCategory.DESERIALIZATION);
    }

    @Test
    void shouldThrowExceptionForInvalidName() {
        assertThatThrownBy(() -> SecurityCategory.valueOf("INVALID"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldHaveCorrectOrdinal() {
        assertThat(SecurityCategory.AUTHORIZATION.ordinal()).isEqualTo(0);
        assertThat(SecurityCategory.CSRF.ordinal()).isEqualTo(1);
        assertThat(SecurityCategory.CORS.ordinal()).isEqualTo(2);
        assertThat(SecurityCategory.SQL_INJECTION.ordinal()).isEqualTo(3);
        assertThat(SecurityCategory.DATA_EXPOSURE.ordinal()).isEqualTo(4);
        assertThat(SecurityCategory.AUTHENTICATION.ordinal()).isEqualTo(5);
        assertThat(SecurityCategory.ENCRYPTION.ordinal()).isEqualTo(6);
        assertThat(SecurityCategory.DESERIALIZATION.ordinal()).isEqualTo(7);
    }

    @Test
    void shouldHaveCorrectToString() {
        assertThat(SecurityCategory.AUTHORIZATION.toString()).isEqualTo("AUTHORIZATION");
        assertThat(SecurityCategory.CSRF.toString()).isEqualTo("CSRF");
        assertThat(SecurityCategory.CORS.toString()).isEqualTo("CORS");
        assertThat(SecurityCategory.SQL_INJECTION.toString()).isEqualTo("SQL_INJECTION");
        assertThat(SecurityCategory.DATA_EXPOSURE.toString()).isEqualTo("DATA_EXPOSURE");
        assertThat(SecurityCategory.AUTHENTICATION.toString()).isEqualTo("AUTHENTICATION");
        assertThat(SecurityCategory.ENCRYPTION.toString()).isEqualTo("ENCRYPTION");
        assertThat(SecurityCategory.DESERIALIZATION.toString()).isEqualTo("DESERIALIZATION");
    }
}