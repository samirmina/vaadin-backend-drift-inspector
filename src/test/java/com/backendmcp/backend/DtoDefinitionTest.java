package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

import java.util.List;

class DtoDefinitionTest {

    @Test
    void shouldCreateDtoDefinitionWithFields() {
        DtoDefinition dto = new DtoDefinition(
                "UserDTO",
                List.of(new DtoField("id", "Long"), new DtoField("name", "String"))
        );

        assertThat(dto.className()).isEqualTo("UserDTO");
        assertThat(dto.fields()).hasSize(2);
        assertThat(dto.fields().get(0).fieldName()).isEqualTo("id");
        assertThat(dto.fields().get(0).fieldType()).isEqualTo("Long");
        assertThat(dto.fields().get(1).fieldName()).isEqualTo("name");
        assertThat(dto.fields().get(1).fieldType()).isEqualTo("String");
    }

    @Test
    void shouldCreateDtoDefinitionWithEmptyFields() {
        DtoDefinition dto = new DtoDefinition("EmptyDTO", List.of());

        assertThat(dto.className()).isEqualTo("EmptyDTO");
        assertThat(dto.fields()).isEmpty();
    }

    @Test
    void shouldHandleNullValues() {
        DtoDefinition dto = new DtoDefinition(null, null);

        assertThat(dto.className()).isNull();
        assertThat(dto.fields()).isNull();
    }

    @Test
    void shouldSupportRecordEquality() {
        DtoDefinition d1 = new DtoDefinition("DTO", List.of(new DtoField("f", "T")));
        DtoDefinition d2 = new DtoDefinition("DTO", List.of(new DtoField("f", "T")));
        DtoDefinition d3 = new DtoDefinition("DTO", List.of(new DtoField("other", "T")));

        assertThat(d1).isEqualTo(d2);
        assertThat(d1).isNotEqualTo(d3);
    }
}