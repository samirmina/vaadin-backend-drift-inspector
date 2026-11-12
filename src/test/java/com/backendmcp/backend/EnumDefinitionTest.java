package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

import java.util.List;

class EnumDefinitionTest {

    @Test
    void shouldCreateEnumDefinitionWithValues() {
        EnumDefinition enumDef = new EnumDefinition("UserRole", List.of("ADMIN", "USER", "GUEST"));

        assertThat(enumDef.enumClass()).isEqualTo("UserRole");
        assertThat(enumDef.values()).hasSize(3);
        assertThat(enumDef.values()).containsExactly("ADMIN", "USER", "GUEST");
    }

    @Test
    void shouldCreateEnumDefinitionWithEmptyValues() {
        EnumDefinition enumDef = new EnumDefinition("EmptyEnum", List.of());

        assertThat(enumDef.enumClass()).isEqualTo("EmptyEnum");
        assertThat(enumDef.values()).isEmpty();
    }

    @Test
    void shouldCreateEnumDefinitionWithManyValues() {
        EnumDefinition enumDef = new EnumDefinition("Status", List.of("PENDING", "ACTIVE", "COMPLETED", "CANCELLED", "FAILED"));

        assertThat(enumDef.values()).hasSize(5);
        assertThat(enumDef.values()).contains("PENDING", "ACTIVE", "COMPLETED", "CANCELLED", "FAILED");
    }

    @Test
    void shouldHandleNullValues() {
        EnumDefinition enumDef = new EnumDefinition(null, null);

        assertThat(enumDef.enumClass()).isNull();
        assertThat(enumDef.values()).isNull();
    }

    @Test
    void shouldSupportRecordEquality() {
        EnumDefinition e1 = new EnumDefinition("E", List.of("A", "B"));
        EnumDefinition e2 = new EnumDefinition("E", List.of("A", "B"));
        EnumDefinition e3 = new EnumDefinition("E", List.of("A", "C"));

        assertThat(e1).isEqualTo(e2);
        assertThat(e1).isNotEqualTo(e3);
    }
}