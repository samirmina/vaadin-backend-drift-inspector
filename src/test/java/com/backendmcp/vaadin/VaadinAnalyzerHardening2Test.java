package com.backendmcp.vaadin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinAnalyzerHardening2Test {

    private VaadinAnalyzer analyzer;
    @TempDir Path tempDir;

    @BeforeEach
    void setUp() { analyzer = new VaadinAnalyzer(); }

    private void write(String name, String content) throws IOException {
        Files.writeString(tempDir.resolve(name), content);
    }

    @Test
    void routePathNormalSingleAndEmptyVariants() throws IOException {
        write("R.java", """
            package p;
            import com.vaadin.flow.router.Route;
            @Route(value = "") class R0 extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}
            @Route(path = "path") class R1 extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}
            @Route("/slash") class R2 extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}
            """);
        VaadinModel model = analyzer.analyze(tempDir);
        assertThat(model.views()).extracting(VaadinView::routePath).contains("/", "/path", "/slash");
    }

    @Test
    void rolesAllowedSingleMemberAndNormalArray() throws IOException {
        write("V.java", """
            package p;
            import com.vaadin.flow.router.Route;
            import javax.annotation.security.RolesAllowed;
            @Route("a") @RolesAllowed("ADMIN") class A extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}
            @Route("b") @RolesAllowed({"USER","MANAGER"}) class B extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}
            """);
        VaadinModel model = analyzer.analyze(tempDir);
        VaadinView a = model.views().stream().filter(v -> v.routePath().equals("/a")).findFirst().orElseThrow();
        VaadinView b = model.views().stream().filter(v -> v.routePath().equals("/b")).findFirst().orElseThrow();
        assertThat(a.rolesAllowed()).containsExactly("ADMIN");
        assertThat(b.rolesAllowed()).contains("USER","MANAGER");
    }

    @Test
    void componentTypeAndNavigationLayoutExtraction() throws IOException {
        write("C.java", """
            package p;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            public class C extends Composite<Button> {}
            """);
        write("V.java", """
            package p;
            import com.vaadin.flow.router.Route;
            @Route(value="home", layout=MainLayout.class)
            public class V extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}
            """);
        VaadinModel model = analyzer.analyze(tempDir);
        assertThat(model.components()).anyMatch(c -> c.componentType().equals("Composite"));
        assertThat(model.navigation()).anyMatch(n -> n.parentLayout().contains("MainLayout") && n.route().equals("/home"));
    }

    @Test
    void binderGridAndVaadinComponentFieldDetection() throws IOException {
        write("G.java", """
            package p;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            @Route("g")
            public class G extends com.vaadin.flow.component.orderedlayout.VerticalLayout {
              private Binder<Person> binder = new Binder<>();
              private Grid<Person> grid = new Grid<>();
              private TextField name;
              public G(){ grid.addColumn(Person::getName).setHeader("Name"); }
            }
            """);
        VaadinModel model = analyzer.analyze(tempDir);
        VaadinView view = model.views().get(0);
        assertThat(view.binderFields()).contains("binder");
        assertThat(view.gridFields()).contains("grid");
        assertThat(view.componentFields()).contains("name");
        assertThat(model.grids()).isNotEmpty();
    }
}
