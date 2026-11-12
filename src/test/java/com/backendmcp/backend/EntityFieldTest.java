package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class EntityFieldTest {

    @Test
    void shouldCreateEntityFieldWithAllFields() {
        EntityField field = new EntityField(
                "User", "id", "Long", "getId", "setId"
        );

        assertThat(field.entityClass()).isEqualTo("User");
        assertThat(field.fieldName()).isEqualTo("id");
        assertThat(field.fieldType()).isEqualTo("Long");
        assertThat(field.getterName()).isEqualTo("getId");
        assertThat(field.setterName()).isEqualTo("setId");
    }

    @Test
    void shouldCreateEntityFieldWithVariousNames() {
        EntityField f1 = new EntityField("User", "firstName", "String", "getFirstName", "setFirstName");
        EntityField f2 = new EntityField("User", "lastName", "String", "getLastName", "setLastName");
        EntityField f3 = new EntityField("Order", "orderDate", "LocalDate", "getOrderDate", "setOrderDate");

        assertThat(f1.getterName()).isEqualTo("getFirstName");
        assertThat(f2.setterName()).isEqualTo("setLastName");
        assertThat(f3.fieldType()).isEqualTo("LocalDate");
    }

    @Test
    void shouldHandleNullValues() {
        EntityField field = new EntityField(null, null, null, null, null);

        assertThat(field.entityClass()).isNull();
        assertThat(field.fieldName()).isNull();
        assertThat(field.fieldType()).isNull();
        assertThat(field.getterName()).isNull();
        assertThat(field.setterName()).isNull();
    }

    @Test
    void shouldSupportRecordEquality() {
        EntityField f1 = new EntityField("E", "f", "T", "getF", "setF");
        EntityField f2 = new EntityField("E", "f", "T", "getF", "setF");
        EntityField f3 = new EntityField("E", "different", "T", "getDifferent", "setDifferent");

        assertThat(f1).isEqualTo(f2);
        assertThat(f1).isNotEqualTo(f3);
    }
}