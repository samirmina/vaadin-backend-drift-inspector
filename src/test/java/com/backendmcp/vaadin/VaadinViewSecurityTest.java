package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class VaadinViewSecurityTest {

    @Test
    void shouldCreateViewWithSecurityFields() {
        VaadinView view = new VaadinView(
            "com.example.AdminView", "/admin/users",
            List.of("UserService"), List.of("binder"), List.of("grid"), List.of("button"),
            List.of("RolesAllowed", "AnonymousAllowed"), List.of("ADMIN", "USER"), true, false
        );

        assertThat(view.viewClass()).isEqualTo("com.example.AdminView");
        assertThat(view.routePath()).isEqualTo("/admin/users");
        assertThat(view.injectedServices()).containsExactly("UserService");
        assertThat(view.binderFields()).containsExactly("binder");
        assertThat(view.gridFields()).containsExactly("grid");
        assertThat(view.componentFields()).containsExactly("button");
        assertThat(view.securityAnnotations()).containsExactly("RolesAllowed", "AnonymousAllowed");
        assertThat(view.rolesAllowed()).containsExactly("ADMIN", "USER");
        assertThat(view.anonymousAllowed()).isTrue();
        assertThat(view.permitAll()).isFalse();
    }

    @Test
    void shouldCreateViewWithPermitAll() {
        VaadinView view = new VaadinView(
            "com.example.PublicView", "/public/info",
            List.of(), List.of(), List.of(), List.of(),
            List.of("PermitAll"), List.of(), false, true
        );

        assertThat(view.permitAll()).isTrue();
        assertThat(view.anonymousAllowed()).isFalse();
        assertThat(view.securityAnnotations()).containsExactly("PermitAll");
    }

    @Test
    void shouldCreateViewWithBackwardCompatibleConstructor() {
        VaadinView view = new VaadinView(
            "com.example.SimpleView", "/simple",
            List.of("Service"), List.of("binder"), List.of("grid"), List.of("component")
        );

        assertThat(view.securityAnnotations()).isEmpty();
        assertThat(view.rolesAllowed()).isEmpty();
        assertThat(view.anonymousAllowed()).isFalse();
        assertThat(view.permitAll()).isFalse();
    }

    @Test
    void shouldHandleEmptyRolesAllowed() {
        VaadinView view = new VaadinView(
            "com.example.View", "/path",
            List.of(), List.of(), List.of(), List.of(),
            List.of("RolesAllowed"), List.of(), false, false
        );

        assertThat(view.rolesAllowed()).isEmpty();
    }
}