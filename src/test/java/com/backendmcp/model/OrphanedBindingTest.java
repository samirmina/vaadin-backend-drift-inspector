package com.backendmcp.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class OrphanedBindingTest {

    @Test
    void shouldCreateOrphanedBindingWithAllFields() {
        OrphanedBinding binding = new OrphanedBinding(
                "TextField", "property", "username", "HIGH"
        );

        assertThat(binding.getVaadinElement()).isEqualTo("TextField");
        assertThat(binding.getBindingType()).isEqualTo("property");
        assertThat(binding.getMissingBackendField()).isEqualTo("username");
        assertThat(binding.getSeverity()).isEqualTo("HIGH");
    }

    @Test
    void shouldCreateOrphanedBindingWithVariousSeverities() {
        OrphanedBinding high = new OrphanedBinding("ComboBox", "item", "status", "HIGH");
        OrphanedBinding medium = new OrphanedBinding("DatePicker", "value", "date", "MEDIUM");
        OrphanedBinding low = new OrphanedBinding("Checkbox", "checked", "active", "LOW");

        assertThat(high.getSeverity()).isEqualTo("HIGH");
        assertThat(medium.getSeverity()).isEqualTo("MEDIUM");
        assertThat(low.getSeverity()).isEqualTo("LOW");
    }

    @Test
    void shouldHandleEmptyStrings() {
        OrphanedBinding binding = new OrphanedBinding("", "", "", "");
        assertThat(binding.getVaadinElement()).isEmpty();
        assertThat(binding.getBindingType()).isEmpty();
        assertThat(binding.getMissingBackendField()).isEmpty();
        assertThat(binding.getSeverity()).isEmpty();
    }

    @Test
    void shouldHandleNullValues() {
        OrphanedBinding binding = new OrphanedBinding(null, null, null, null);
        assertThat(binding.getVaadinElement()).isNull();
        assertThat(binding.getBindingType()).isNull();
        assertThat(binding.getMissingBackendField()).isNull();
        assertThat(binding.getSeverity()).isNull();
    }

    @Test
    void shouldHandleSpecialCharacters() {
        OrphanedBinding binding = new OrphanedBinding(
                "TextField", "property", "user.name@domain.com", "HIGH"
        );
        assertThat(binding.getMissingBackendField()).isEqualTo("user.name@domain.com");
    }
}