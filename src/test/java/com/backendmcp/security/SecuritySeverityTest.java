package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class SecuritySeverityTest {

    @Test
    void shouldHaveAllEnumValues() {
        SecuritySeverity[] values = SecuritySeverity.values();

        assertThat(values).hasSize(5);
        assertThat(values).containsExactly(
                SecuritySeverity.CRITICAL,
                SecuritySeverity.HIGH,
                SecuritySeverity.MEDIUM,
                SecuritySeverity.LOW,
                SecuritySeverity.INFO
        );
    }

    @Test
    void shouldGetValueByName() {
        assertThat(SecuritySeverity.valueOf("CRITICAL")).isEqualTo(SecuritySeverity.CRITICAL);
        assertThat(SecuritySeverity.valueOf("HIGH")).isEqualTo(SecuritySeverity.HIGH);
        assertThat(SecuritySeverity.valueOf("MEDIUM")).isEqualTo(SecuritySeverity.MEDIUM);
        assertThat(SecuritySeverity.valueOf("LOW")).isEqualTo(SecuritySeverity.LOW);
        assertThat(SecuritySeverity.valueOf("INFO")).isEqualTo(SecuritySeverity.INFO);
    }

    @Test
    void shouldThrowExceptionForInvalidName() {
        assertThatThrownBy(() -> SecuritySeverity.valueOf("INVALID"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldHaveCorrectOrdinal() {
        assertThat(SecuritySeverity.CRITICAL.ordinal()).isEqualTo(0);
        assertThat(SecuritySeverity.HIGH.ordinal()).isEqualTo(1);
        assertThat(SecuritySeverity.MEDIUM.ordinal()).isEqualTo(2);
        assertThat(SecuritySeverity.LOW.ordinal()).isEqualTo(3);
        assertThat(SecuritySeverity.INFO.ordinal()).isEqualTo(4);
    }

    @Test
    void shouldHaveCorrectToString() {
        assertThat(SecuritySeverity.CRITICAL.toString()).isEqualTo("CRITICAL");
        assertThat(SecuritySeverity.HIGH.toString()).isEqualTo("HIGH");
        assertThat(SecuritySeverity.MEDIUM.toString()).isEqualTo("MEDIUM");
        assertThat(SecuritySeverity.LOW.toString()).isEqualTo("LOW");
        assertThat(SecuritySeverity.INFO.toString()).isEqualTo("INFO");
    }
}