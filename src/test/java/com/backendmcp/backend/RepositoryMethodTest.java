package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

import java.util.List;
import java.util.Optional;

class RepositoryMethodTest {

    @Test
    void shouldCreateRepositoryMethodWithAllFields() {
        RepositoryMethod method = new RepositoryMethod(
                "UserRepository",
                "findByUsername",
                "User",
                List.of("String"),
                List.of("username"),
                RepositoryMethod.QueryType.DERIVED,
                "",
                false,
                false,
                "",
                List.of(),
                Optional.empty()
        );

        assertThat(method.repositoryInterface()).isEqualTo("UserRepository");
        assertThat(method.methodName()).isEqualTo("findByUsername");
        assertThat(method.returnType()).isEqualTo("User");
        assertThat(method.parameterTypes()).containsExactly("String");
        assertThat(method.parameterNames()).containsExactly("username");
        assertThat(method.queryType()).isEqualTo(RepositoryMethod.QueryType.DERIVED);
        assertThat(method.queryValue()).isEmpty();
        assertThat(method.isModifying()).isFalse();
        assertThat(method.isNative()).isFalse();
        assertThat(method.lockMode()).isEmpty();
        assertThat(method.entityGraphAttributes()).isEmpty();
        assertThat(method.specificationType()).isEmpty();
    }

    @Test
    void shouldCreateRepositoryMethodWithAnnotatedQuery() {
        RepositoryMethod method = new RepositoryMethod(
                "UserRepository",
                "customQuery",
                "List<User>",
                List.of("String", "Integer"),
                List.of("name", "age"),
                RepositoryMethod.QueryType.ANNOTATED_QUERY,
                "SELECT u FROM User u WHERE u.name = :name AND u.age > :age",
                false,
                false,
                "",
                List.of(),
                Optional.empty()
        );

        assertThat(method.queryType()).isEqualTo(RepositoryMethod.QueryType.ANNOTATED_QUERY);
        assertThat(method.queryValue()).contains("SELECT u FROM User");
        assertThat(method.parameterTypes()).containsExactly("String", "Integer");
        assertThat(method.parameterNames()).containsExactly("name", "age");
    }

    @Test
    void shouldCreateRepositoryMethodWithEntityGraph() {
        RepositoryMethod method = new RepositoryMethod(
                "UserRepository",
                "findWithGraph",
                "User",
                List.of("Long"),
                List.of("id"),
                RepositoryMethod.QueryType.ENTITY_GRAPH,
                "",
                false,
                false,
                "",
                List.of("address", "orders"),
                Optional.empty()
        );

        assertThat(method.queryType()).isEqualTo(RepositoryMethod.QueryType.ENTITY_GRAPH);
        assertThat(method.entityGraphAttributes()).containsExactly("address", "orders");
    }

    @Test
    void shouldCreateRepositoryMethodWithSpecification() {
        RepositoryMethod method = new RepositoryMethod(
                "UserRepository",
                "findBySpec",
                "List<User>",
                List.of("Specification<User>"),
                List.of("spec"),
                RepositoryMethod.QueryType.SPECIFICATION,
                "",
                false,
                false,
                "",
                List.of(),
                Optional.of("Specification<User>")
        );

        assertThat(method.queryType()).isEqualTo(RepositoryMethod.QueryType.SPECIFICATION);
        assertThat(method.specificationType()).contains("Specification<User>");
    }

    @Test
    void shouldCreateRepositoryMethodWithModifyingAndNative() {
        RepositoryMethod method = new RepositoryMethod(
                "UserRepository",
                "deleteInactive",
                "int",
                List.of("LocalDate"),
                List.of("date"),
                RepositoryMethod.QueryType.ANNOTATED_QUERY,
                "DELETE FROM User u WHERE u.lastLogin < :date",
                true,
                true,
                "",
                List.of(),
                Optional.empty()
        );

        assertThat(method.isModifying()).isTrue();
        assertThat(method.isNative()).isTrue();
        assertThat(method.queryValue()).contains("DELETE FROM User");
    }

    @Test
    void shouldCreateRepositoryMethodWithLockMode() {
        RepositoryMethod method = new RepositoryMethod(
                "UserRepository",
                "findWithLock",
                "User",
                List.of("Long"),
                List.of("id"),
                RepositoryMethod.QueryType.ANNOTATED_QUERY,
                "",
                false,
                false,
                "PESSIMISTIC_WRITE",
                List.of(),
                Optional.empty()
        );

        assertThat(method.lockMode()).isEqualTo("PESSIMISTIC_WRITE");
    }

    @Test
    void shouldSupportQueryTypeEnum() {
        RepositoryMethod.QueryType[] values = RepositoryMethod.QueryType.values();

        assertThat(values).hasSize(9);
        assertThat(values).contains(
                RepositoryMethod.QueryType.DERIVED,
                RepositoryMethod.QueryType.ANNOTATED_QUERY,
                RepositoryMethod.QueryType.NAMED_QUERY,
                RepositoryMethod.QueryType.SPECIFICATION,
                RepositoryMethod.QueryType.QUERY_BY_EXAMPLE,
                RepositoryMethod.QueryType.ENTITY_GRAPH,
                RepositoryMethod.QueryType.PROJECTION,
                RepositoryMethod.QueryType.DELETE_QUERY,
                RepositoryMethod.QueryType.UNKNOWN
        );
    }

    @Test
    void shouldSupportRecordEquality() {
        RepositoryMethod m1 = new RepositoryMethod("R", "m", "R", List.of(), List.of(), RepositoryMethod.QueryType.DERIVED, "", false, false, "", List.of(), Optional.empty());
        RepositoryMethod m2 = new RepositoryMethod("R", "m", "R", List.of(), List.of(), RepositoryMethod.QueryType.DERIVED, "", false, false, "", List.of(), Optional.empty());
        RepositoryMethod m3 = new RepositoryMethod("R", "m", "R", List.of(), List.of(), RepositoryMethod.QueryType.ANNOTATED_QUERY, "", false, false, "", List.of(), Optional.empty());

        assertThat(m1).isEqualTo(m2);
        assertThat(m1).isNotEqualTo(m3);
    }
}