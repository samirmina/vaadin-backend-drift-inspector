package com.backendmcp.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class BackendFeatureTest {

    @Test
    void shouldCreateBackendFeatureWithAllFields() {
        BackendFeature feature = new BackendFeature(
                "getUser", "REST_ENDPOINT", "com.example.UserController",
                "Returns user by ID"
        );

        assertThat(feature.name()).isEqualTo("getUser");
        assertThat(feature.type()).isEqualTo("REST_ENDPOINT");
        assertThat(feature.className()).isEqualTo("com.example.UserController");
        assertThat(feature.description()).isEqualTo("Returns user by ID");
    }

    @Test
    void shouldCreateBackendFeatureWithVariousTypes() {
        BackendFeature rest = new BackendFeature("getUser", "REST_ENDPOINT", "Controller", "GET /users/{id}");
        BackendFeature service = new BackendFeature("findUser", "SERVICE_METHOD", "UserService", "Find by ID");
        BackendFeature repository = new BackendFeature("findById", "REPOSITORY_METHOD", "UserRepository", "DB query");
        BackendFeature dto = new BackendFeature("UserDto", "DTO", "dto", "Data transfer object");
        BackendFeature entity = new BackendFeature("User", "ENTITY", "entity", "JPA entity");
        BackendFeature enumType = new BackendFeature("UserRole", "ENUM", "enums", "User roles");

        assertThat(rest.type()).isEqualTo("REST_ENDPOINT");
        assertThat(service.type()).isEqualTo("SERVICE_METHOD");
        assertThat(repository.type()).isEqualTo("REPOSITORY_METHOD");
        assertThat(dto.type()).isEqualTo("DTO");
        assertThat(entity.type()).isEqualTo("ENTITY");
        assertThat(enumType.type()).isEqualTo("ENUM");
    }

    @Test
    void shouldHandleEmptyStrings() {
        BackendFeature feature = new BackendFeature("", "", "", "");
        assertThat(feature.name()).isEmpty();
        assertThat(feature.type()).isEmpty();
        assertThat(feature.className()).isEmpty();
        assertThat(feature.description()).isEmpty();
    }

    @Test
    void shouldHandleNullValues() {
        BackendFeature feature = new BackendFeature(null, null, null, null);
        assertThat(feature.name()).isNull();
        assertThat(feature.type()).isNull();
        assertThat(feature.className()).isNull();
        assertThat(feature.description()).isNull();
    }

    @Test
    void shouldSupportRecordEquality() {
        BackendFeature f1 = new BackendFeature("name", "type", "class", "desc");
        BackendFeature f2 = new BackendFeature("name", "type", "class", "desc");
        BackendFeature f3 = new BackendFeature("different", "type", "class", "desc");

        assertThat(f1).isEqualTo(f2);
        assertThat(f1).isNotEqualTo(f3);
    }

    @Test
    void shouldHaveCorrectToString() {
        BackendFeature feature = new BackendFeature("method", "SERVICE_METHOD", "UserService", "Description");
        String toString = feature.toString();

        assertThat(toString).contains("name=method");
        assertThat(toString).contains("type=SERVICE_METHOD");
        assertThat(toString).contains("className=UserService");
        assertThat(toString).contains("description=Description");
    }
}