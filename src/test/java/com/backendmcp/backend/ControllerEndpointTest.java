package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

import java.util.List;

class ControllerEndpointTest {

    @Test
    void shouldCreateControllerEndpointWithAllFields() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
                "com.example.UserController",
                "getUser",
                "GET",
                "/api/users/{id}",
                "UserDTO",
                List.of("Long"),
                List.of("id"),
                List.of("PathVariable"),
                "UserService"
        );

        assertThat(endpoint.controllerClass()).isEqualTo("com.example.UserController");
        assertThat(endpoint.methodName()).isEqualTo("getUser");
        assertThat(endpoint.httpMethod()).isEqualTo("GET");
        assertThat(endpoint.path()).isEqualTo("/api/users/{id}");
        assertThat(endpoint.returnType()).isEqualTo("UserDTO");
        assertThat(endpoint.parameterTypes()).containsExactly("Long");
        assertThat(endpoint.parameterNames()).containsExactly("id");
        assertThat(endpoint.parameterAnnotations()).containsExactly("PathVariable");
        assertThat(endpoint.serviceCalled()).isEqualTo("UserService");
    }

    @Test
    void shouldCreateControllerEndpointWithEmptyLists() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
                "Controller", "method", "POST", "/api", "Void", List.of(), List.of(), List.of(), ""
        );

        assertThat(endpoint.parameterTypes()).isEmpty();
        assertThat(endpoint.parameterNames()).isEmpty();
        assertThat(endpoint.parameterAnnotations()).isEmpty();
        assertThat(endpoint.serviceCalled()).isEmpty();
    }

    @Test
    void shouldHandleNullValues() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
                null, null, null, null, null, null, null, null, null
        );

        assertThat(endpoint.controllerClass()).isNull();
        assertThat(endpoint.methodName()).isNull();
        assertThat(endpoint.httpMethod()).isNull();
        assertThat(endpoint.path()).isNull();
        assertThat(endpoint.returnType()).isNull();
        assertThat(endpoint.parameterTypes()).isNull();
        assertThat(endpoint.parameterNames()).isNull();
        assertThat(endpoint.parameterAnnotations()).isNull();
        assertThat(endpoint.serviceCalled()).isNull();
    }

    @Test
    void shouldSupportRecordEquality() {
        ControllerEndpoint e1 = new ControllerEndpoint("C", "m", "GET", "/", "R", List.of(), List.of(), List.of(), "");
        ControllerEndpoint e2 = new ControllerEndpoint("C", "m", "GET", "/", "R", List.of(), List.of(), List.of(), "");
        ControllerEndpoint e3 = new ControllerEndpoint("C", "m", "POST", "/", "R", List.of(), List.of(), List.of(), "");

        assertThat(e1).isEqualTo(e2);
        assertThat(e1).isNotEqualTo(e3);
    }
}