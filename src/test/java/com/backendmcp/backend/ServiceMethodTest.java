package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

import java.util.List;

class ServiceMethodTest {

    @Test
    void shouldCreateServiceMethodWithAllFields() {
        ServiceMethod method = new ServiceMethod(
                "UserService",
                "findUser",
                "UserDTO",
                List.of("Long"),
                List.of("repository.findById", "mapper.map")
        );

        assertThat(method.serviceClass()).isEqualTo("UserService");
        assertThat(method.methodName()).isEqualTo("findUser");
        assertThat(method.returnType()).isEqualTo("UserDTO");
        assertThat(method.parameterTypes()).containsExactly("Long");
        assertThat(method.calledMethods()).containsExactly("repository.findById", "mapper.map");
    }

    @Test
    void shouldCreateServiceMethodWithEmptyLists() {
        ServiceMethod method = new ServiceMethod("Service", "method", "Void", List.of(), List.of());

        assertThat(method.parameterTypes()).isEmpty();
        assertThat(method.calledMethods()).isEmpty();
    }

    @Test
    void shouldHandleNullValues() {
        ServiceMethod method = new ServiceMethod(null, null, null, null, null);

        assertThat(method.serviceClass()).isNull();
        assertThat(method.methodName()).isNull();
        assertThat(method.returnType()).isNull();
        assertThat(method.parameterTypes()).isNull();
        assertThat(method.calledMethods()).isNull();
    }

    @Test
    void shouldSupportRecordEquality() {
        ServiceMethod m1 = new ServiceMethod("S", "m", "R", List.of(), List.of());
        ServiceMethod m2 = new ServiceMethod("S", "m", "R", List.of(), List.of());
        ServiceMethod m3 = new ServiceMethod("S", "different", "R", List.of(), List.of());

        assertThat(m1).isEqualTo(m2);
        assertThat(m1).isNotEqualTo(m3);
    }
}