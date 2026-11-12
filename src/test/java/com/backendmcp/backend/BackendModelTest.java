package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

class BackendModelTest {

    @Test
    void shouldCreateBackendModelWithAllFields() {
        ControllerEndpoint endpoint = new ControllerEndpoint(
                "UserController", "getUser", "GET", "/api/users/1", "UserDTO",
                List.of(), List.of(), List.of(), "UserService"
        );
        ServiceMethod service = new ServiceMethod("UserService", "findUser", "UserDTO", List.of(), List.of());
        RepositoryMethod repo = new RepositoryMethod(
                "UserRepository", "findById", "Optional<User>", List.of("Long"), List.of("id"),
                RepositoryMethod.QueryType.DERIVED, "", false, false, "", List.of(), Optional.empty()
        );
        EntityField entity = new EntityField("User", "id", "Long", "getId", "setId");
        DtoDefinition dto = new DtoDefinition("UserDTO", List.of(new DtoField("id", "Long")));
        EnumDefinition enumDef = new EnumDefinition("UserRole", List.of("ADMIN", "USER"));

        BackendModel model = new BackendModel(
                List.of(endpoint), List.of(service), List.of(repo),
                List.of(entity), List.of(dto), List.of(enumDef), Map.of("UserService", "UserService")
        );

        assertThat(model.endpoints()).hasSize(1);
        assertThat(model.serviceMethods()).hasSize(1);
        assertThat(model.repositoryMethods()).hasSize(1);
        assertThat(model.entityFields()).hasSize(1);
        assertThat(model.dtos()).hasSize(1);
        assertThat(model.enums()).hasSize(1);
        assertThat(model.serviceToClassMap()).containsEntry("UserService", "UserService");
    }

    @Test
    void shouldCreateEmptyBackendModel() {
        BackendModel model = new BackendModel(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        assertThat(model.endpoints()).isEmpty();
        assertThat(model.serviceMethods()).isEmpty();
        assertThat(model.repositoryMethods()).isEmpty();
        assertThat(model.entityFields()).isEmpty();
        assertThat(model.dtos()).isEmpty();
        assertThat(model.enums()).isEmpty();
        assertThat(model.serviceToClassMap()).isEmpty();
    }

    @Test
    void shouldSupportRecordEquality() {
        BackendModel m1 = new BackendModel(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        BackendModel m2 = new BackendModel(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        BackendModel m3 = new BackendModel(List.of(new ControllerEndpoint("C", "m", "GET", "/", "R", List.of(), List.of(), List.of(), "")), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());

        assertThat(m1).isEqualTo(m2);
        assertThat(m1).isNotEqualTo(m3);
    }
}