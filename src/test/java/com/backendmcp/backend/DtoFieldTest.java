package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class DtoFieldTest {

    @Test
    void shouldCreateDtoFieldWithAllFields() {
        DtoField field = new DtoField("id", "Long");

        assertThat(field.fieldName()).isEqualTo("id");
        assertThat(field.fieldType()).isEqualTo("Long");
    }

    @Test
    void shouldCreateDtoFieldWithVariousTypes() {
        DtoField f1 = new DtoField("name", "String");
        DtoField f2 = new DtoField("age", "Integer");
        DtoField f3 = new DtoField("active", "Boolean");
        DtoField f4 = new DtoField("createdAt", "LocalDateTime");

        assertThat(f1.fieldType()).isEqualTo("String");
        assertThat(f2.fieldType()).isEqualTo("Integer");
        assertThat(f3.fieldType()).isEqualTo("Boolean");
        assertThat(f4.fieldType()).isEqualTo("LocalDateTime");
    }

    @Test
    void shouldHandleNullValues() {
        DtoField field = new DtoField(null, null);

        assertThat(field.fieldName()).isNull();
        assertThat(field.fieldType()).isNull();
    }

    @Test
    void shouldSupportRecordEquality() {
        DtoField f1 = new DtoField("name", "String");
        DtoField f2 = new DtoField("name", "String");
        DtoField f3 = new DtoField("other", "String");

        assertThat(f1).isEqualTo(f2);
        assertThat(f1).isNotEqualTo(f3);
    }
}