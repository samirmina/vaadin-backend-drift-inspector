package com.backendmcp.vaadin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinAnalyzerHardeningTest {

    private VaadinAnalyzer analyzer;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        analyzer = new VaadinAnalyzer();
    }

    private void write(String name, String content) throws IOException {
        Files.writeString(tempDir.resolve(name), content);
    }

    @Test
    void viewSecurityAnnotationsRolesAndFlags() throws IOException {
        write("SecView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import javax.annotation.security.*;
            @Route("sec")
            @RolesAllowed({"ADMIN","USER"})
            @AnonymousAllowed
            @PermitAll
            public class SecView extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}
            """);
        VaadinModel model = analyzer.analyze(tempDir);
        VaadinView view = model.views().get(0);
        assertThat(view.rolesAllowed()).contains("ADMIN", "USER");
        assertThat(view.anonymousAllowed()).isTrue();
        assertThat(view.permitAll()).isTrue();
        assertThat(view.securityAnnotations()).contains("RolesAllowed", "AnonymousAllowed", "PermitAll");
    }

    @Test
    void routePathVariantsAndLayout() throws IOException {
        write("R1.java", "package p; import com.vaadin.flow.router.Route; @Route public class R1 extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}");
        write("R2.java", "package p; import com.vaadin.flow.router.Route; @Route(\"plain\") public class R2 extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}");
        write("R3.java", "package p; import com.vaadin.flow.router.Route; @Route(value=\"v\", layout=MainLayout.class) public class R3 extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}");
        VaadinModel model = analyzer.analyze(tempDir);
        assertThat(model.views()).extracting(VaadinView::routePath).contains("/", "/plain", "/v");
        assertThat(model.navigation()).anyMatch(n -> n.parentLayout().contains("MainLayout"));
    }

    @Test
    void injectedServicesFromFieldAndCtorParams() throws IOException {
        write("SvcView.java", """
            package p;
            import com.vaadin.flow.router.Route;
            import jakarta.inject.Inject;
            import org.springframework.beans.factory.annotation.Autowired;
            @Route("svc")
            public class SvcView extends com.vaadin.flow.component.orderedlayout.VerticalLayout {
                @Inject private UserService f1;
                SvcView(@Autowired OrderService os, @Inject AuditService as) {}
            }
            """);
        VaadinModel model = analyzer.analyze(tempDir);
        VaadinView view = model.views().get(0);
        assertThat(view.injectedServices()).contains("UserService", "OrderService", "AuditService");
    }

    @Test
    void gridBinderAndComponentExtraction() throws IOException {
        write("GView.java", """
            package p;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.button.Button;
            @Route("g")
            public class GView extends com.vaadin.flow.component.orderedlayout.VerticalLayout {
                private Grid<Person> grid = new Grid<>(Person.class);
                private Binder<Person> binder = new Binder<>(Person.class);
                private Button b;
                public GView() {
                    grid.addColumn(Person::getName).setHeader("Name");
                    grid.addColumn("Email");
                }
            }
            """);
        VaadinModel model = analyzer.analyze(tempDir);
        assertThat(model.views()).hasSize(1);
        assertThat(model.views().get(0).componentFields()).contains("b");
        assertThat(model.grids()).hasSize(1);
        assertThat(model.grids().get(0).itemType()).isEqualTo("Person");
        assertThat(model.binders()).hasSize(1);
        assertThat(model.binders().get(0).beanType()).isEqualTo("Person");
    }

    @Test
    void componentWithEventsAndInjectedServices() throws IOException {
        write("MyComp.java", """
            package p;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.ClickEvent;
            import jakarta.inject.Inject;
            public class MyComp extends Composite<Button> {
                @Inject private UserService svc;
                public void onClick(ClickEvent<Button> e) {}
            }
            """);
        VaadinModel model = analyzer.analyze(tempDir);
        assertThat(model.components()).hasSize(1);
        VaadinComponent c = model.components().get(0);
        assertThat(c.injectedServices()).contains("UserService");
        assertThat(c.eventHandlers()).contains("onClick");
        assertThat(c.componentType()).isEqualTo("Composite");
    }

    @Test
    void invalidFileDoesNotBreakAnalysis() throws IOException {
        write("Bad.java", "class { broken");
        write("Ok.java", "package p; import com.vaadin.flow.router.Route; @Route(\"ok\") public class Ok extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}");
        VaadinModel model = analyzer.analyze(tempDir);
        assertThat(model.views()).extracting(VaadinView::routePath).contains("/ok");
    }
}
