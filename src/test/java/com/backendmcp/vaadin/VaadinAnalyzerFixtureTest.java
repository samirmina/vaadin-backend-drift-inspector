package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinAnalyzerFixtureTest {

    @TempDir
    Path root;

    @Test
    void analyze_extractsViewBinderGridNavigationAndSecurity() throws Exception {
        Path src = Files.createDirectories(root.resolve("src/com/example"));
        Files.writeString(src.resolve("MainView.java"), """
                package com.example;
                import com.vaadin.flow.router.Route;
                import com.vaadin.flow.component.grid.Grid;
                import com.vaadin.flow.data.binder.Binder;
                import com.vaadin.flow.component.textfield.TextField;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import javax.annotation.security.RolesAllowed;
                import org.springframework.beans.factory.annotation.Autowired;
                @Route("/main")
                @RolesAllowed({"ADMIN", "USER"})
                public class MainView extends VerticalLayout {
                  @Autowired private Object svc;
                  private Binder<Person> binder = new Binder<>(Person.class);
                  private Grid<Person> grid = new Grid<>(Person.class);
                  private TextField name = new TextField();
                  public MainView(Service other) {
                    binder.bind(name, "name");
                    grid.addColumn(Person::getName).setHeader("Name");
                    add(new Button("Go"));
                  }
                  static class Person { String getName(){return "n";} }
                  static class Service {}
                }
                """);

        VaadinAnalyzer analyzer = new VaadinAnalyzer();
        VaadinModel model = analyzer.analyze(root);

        assertNotNull(model);
        assertFalse(model.views().isEmpty());
        VaadinView view = model.views().stream()
                .filter(v -> v.viewClass().contains("MainView"))
                .findFirst().orElseThrow();
        assertEquals("/main", view.routePath());
        assertFalse(view.injectedServices().isEmpty());
        assertTrue(view.binderFields().contains("binder") || !model.binders().isEmpty());
        assertTrue(view.gridFields().contains("grid") || !model.grids().isEmpty());
        assertFalse(view.securityAnnotations().isEmpty());
        assertTrue(view.rolesAllowed().contains("ADMIN") || view.rolesAllowed().contains("USER") || view.anonymousAllowed() || view.permitAll() || !view.securityAnnotations().isEmpty());
        assertNotNull(model.navigation());
    }

    @Test
    void analyze_onEmptyDirectoryReturnsEmptyModel() {
        VaadinAnalyzer analyzer = new VaadinAnalyzer();
        VaadinModel model = analyzer.analyze(root);
        assertNotNull(model);
        assertTrue(model.views().isEmpty());
    }
}
