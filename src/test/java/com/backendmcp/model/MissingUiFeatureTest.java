package com.backendmcp.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class MissingUiFeatureTest {

    @Test
    void shouldCreateMissingUiFeatureWithAllFields() {
        MissingUiFeature feature = new MissingUiFeature(
                "com.example.UserController",
                "getUser",
                "/api/users/{id}",
                "UserDto"
        );

        assertThat(feature.getControllerClass()).isEqualTo("com.example.UserController");
        assertThat(feature.getMethodName()).isEqualTo("getUser");
        assertThat(feature.getEndpoint()).isEqualTo("/api/users/{id}");
        assertThat(feature.getReturnType()).isEqualTo("UserDto");
    }

    @Test
    void shouldHandleVariousHttpMethods() {
        MissingUiFeature get = new MissingUiFeature("Controller", "getUser", "GET /users", "List<User>");
        MissingUiFeature post = new MissingUiFeature("Controller", "createUser", "POST /users", "User");
        MissingUiFeature put = new MissingUiFeature("Controller", "updateUser", "PUT /users/{id}", "User");
        MissingUiFeature delete = new MissingUiFeature("Controller", "deleteUser", "DELETE /users/{id}", "Void");

        assertThat(get.getEndpoint()).contains("GET");
        assertThat(post.getEndpoint()).contains("POST");
        assertThat(put.getEndpoint()).contains("PUT");
        assertThat(delete.getEndpoint()).contains("DELETE");
    }

    @Test
    void shouldHandleEmptyStrings() {
        MissingUiFeature feature = new MissingUiFeature("", "", "", "");
        assertThat(feature.getControllerClass()).isEmpty();
        assertThat(feature.getMethodName()).isEmpty();
        assertThat(feature.getEndpoint()).isEmpty();
        assertThat(feature.getReturnType()).isEmpty();
    }

    @Test
    void shouldHandleNullValues() {
        MissingUiFeature feature = new MissingUiFeature(null, null, null, null);
        assertThat(feature.getControllerClass()).isNull();
        assertThat(feature.getMethodName()).isNull();
        assertThat(feature.getEndpoint()).isNull();
        assertThat(feature.getReturnType()).isNull();
    }

    @Test
    void shouldHandleComplexReturnTypes() {
        MissingUiFeature feature = new MissingUiFeature(
                "Controller", "method", "/path", "ResponseEntity<List<CustomDto>>"
        );
        assertThat(feature.getReturnType()).isEqualTo("ResponseEntity<List<CustomDto>>");
    }
}