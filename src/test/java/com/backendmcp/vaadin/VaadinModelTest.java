package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class VaadinModelTest {

    @Test
    void vaadinModel_constructor_andAccessors() {
        VaadinView view = new VaadinView("View", "/view", List.of(), List.of(), List.of(), List.of());
        VaadinComponent component = new VaadinComponent("Component", "Type", List.of(), List.of());
        BinderUsage binder = new BinderUsage("View", "binder", "Bean", List.of());
        GridUsage grid = new GridUsage("View", "grid", "Item", List.of());
        NavigationItem nav = new NavigationItem("/view", "View", "");

        VaadinModel model = new VaadinModel(
            List.of(view),
            List.of(component),
            List.of(binder),
            List.of(grid),
            List.of(nav),
            Map.of("View", "/view")
        );

        assertThat(model.views()).hasSize(1);
        assertThat(model.components()).hasSize(1);
        assertThat(model.binders()).hasSize(1);
        assertThat(model.grids()).hasSize(1);
        assertThat(model.navigation()).hasSize(1);
        assertThat(model.viewToRouteMap()).hasSize(1);
    }

    @Test
    void vaadinModel_emptyLists_returnsEmpty() {
        VaadinModel model = new VaadinModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );

        assertThat(model.views()).isEmpty();
        assertThat(model.components()).isEmpty();
        assertThat(model.binders()).isEmpty();
        assertThat(model.grids()).isEmpty();
        assertThat(model.navigation()).isEmpty();
        assertThat(model.viewToRouteMap()).isEmpty();
    }

    @Test
    void vaadinView_constructor_andAccessors() {
        VaadinView view = new VaadinView(
            "com.example.View",
            "/view",
            List.of("Service1", "Service2"),
            List.of("binder1"),
            List.of("grid1"),
            List.of("button1", "field1")
        );

        assertThat(view.viewClass()).isEqualTo("com.example.View");
        assertThat(view.routePath()).isEqualTo("/view");
        assertThat(view.injectedServices()).containsExactly("Service1", "Service2");
        assertThat(view.binderFields()).containsExactly("binder1");
        assertThat(view.gridFields()).containsExactly("grid1");
        assertThat(view.componentFields()).containsExactly("button1", "field1");
    }

    @Test
    void vaadinComponent_constructor_andAccessors() {
        VaadinComponent component = new VaadinComponent(
            "com.example.Component",
            "CustomComponent",
            List.of("Service1"),
            List.of("onClick", "onSubmit")
        );

        assertThat(component.componentClass()).isEqualTo("com.example.Component");
        assertThat(component.componentType()).isEqualTo("CustomComponent");
        assertThat(component.injectedServices()).containsExactly("Service1");
        assertThat(component.eventHandlers()).containsExactly("onClick", "onSubmit");
    }

    @Test
    void binderUsage_constructor_andAccessors() {
        BinderBinding binding = new BinderBinding("field", "property", "field");
        BinderUsage usage = new BinderUsage("View", "binder", "Bean", List.of(binding));

        assertThat(usage.viewClass()).isEqualTo("View");
        assertThat(usage.binderFieldName()).isEqualTo("binder");
        assertThat(usage.beanType()).isEqualTo("Bean");
        assertThat(usage.bindings()).hasSize(1);
    }

    @Test
    void binderBinding_constructor_andAccessors() {
        BinderBinding binding = new BinderBinding("fieldName", "propertyPath", "methodReference");

        assertThat(binding.fieldName()).isEqualTo("fieldName");
        assertThat(binding.propertyPath()).isEqualTo("propertyPath");
        assertThat(binding.bindingType()).isEqualTo("methodReference");
    }

    @Test
    void gridUsage_constructor_andAccessors() {
        GridColumn column = new GridColumn("property", "Header", "valueProvider");
        GridUsage usage = new GridUsage("View", "grid", "Item", List.of(column));

        assertThat(usage.viewClass()).isEqualTo("View");
        assertThat(usage.gridFieldName()).isEqualTo("grid");
        assertThat(usage.itemType()).isEqualTo("Item");
        assertThat(usage.columns()).hasSize(1);
    }

    @Test
    void gridColumn_constructor_andAccessors() {
        GridColumn column = new GridColumn("name", "Name", "User::getName");

        assertThat(column.property()).isEqualTo("name");
        assertThat(column.header()).isEqualTo("Name");
        assertThat(column.valueProvider()).isEqualTo("User::getName");
    }

    @Test
    void navigationItem_constructor_andAccessors() {
        NavigationItem item = new NavigationItem("/view", "View", "Layout.class");

        assertThat(item.route()).isEqualTo("/view");
        assertThat(item.viewClass()).isEqualTo("View");
        assertThat(item.parentLayout()).isEqualTo("Layout.class");
    }
}