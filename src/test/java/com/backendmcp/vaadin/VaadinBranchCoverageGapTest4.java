package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest4 {

    @TempDir
    Path root;

    private Path write(String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
        return p;
    }

    @Test
    void styleAnalyzer_missingCssAndThemeBranchPaths() throws Exception {
        write("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.html.Span;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("s")
            public class S extends VerticalLayout {
              private Button plain = new Button();
              public S() {
                Button b = new Button("x");
                b.getStyle().set("color", "rgb(1,2,3)");
                b.getStyle().set("color", "var(--lumo-primary-color)");
                b.getStyle().set("background-color", "rgba(0,0,0,0)");
                b.getStyle().set("border-radius", "2rem");
                b.getStyle().set("padding", "1em");
                b.getStyle().set("margin", "0");
                b.getStyle().set("width", "100%");
                b.setWidth("100%");
                b.setHeight("10em");
                b.setMinWidth("1rem");
                b.setMaxHeight("2em");
                TextField tf = new TextField();
                tf.addThemeName("small");
                add(b, tf, new Span(), new Button());
                addClassName("root");
              }
            }
            """);
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void accessibilityAnalyzer_buttonIconAndLabelBranches() throws Exception {
        write("v/A.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.icon.VaadinIcon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              public A() {
                Button iconOnly = new Button(new Icon(VaadinIcon.PLUS));
                add(iconOnly);
                Button text = new Button("Save");
                add(text);
                TextField tf = new TextField();
                add(tf);
                TextField labeled = new TextField("Name");
                add(labeled);
                Icon i = new Icon();
                add(i);
                Button b = new Button();
                b.setAriaLabel("x");
                add(b);
              }
            }
            """);
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutAnalyzer_and_fixer_alignmentDirectionBranches() throws Exception {
        write("v/L.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("l")
            public class L extends VerticalLayout {
              public L() {
                HorizontalLayout hl = new HorizontalLayout();
                hl.add(new Button());
                hl.add(new Icon());
                hl.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.BASELINE);
                add(hl);
                VerticalLayout vl = new VerticalLayout();
                vl.add(new Button("ok"));
                vl.setWidthFull();
                vl.setHeightFull();
                add(vl);
                Button b = new Button();
                b.setWidth("123px");
                b.setHeight("45px");
                add(b);
              }
            }
            """);
        VaadinLayoutReport lr = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        assertNotNull(lr.toSummary());
        VaadinLayoutFixResult fr = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(fr.toSummary());
    }

    @Test
    void userFlowAnalyzer_routerLinkFieldAndConstructorNav() throws Exception {
        write("v/Main.java", """
            package v;
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("main")
            public class Main extends AppLayout {
              private RouterLink home = new RouterLink("Home", Home.class);
              private RouterLink dash = new RouterLink("Dash", Dash.class);
              public Main() {
                addToNavbar(home, dash);
              }
            }
            """);
        write("v/Home.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"\") public class Home extends VerticalLayout {}");
        write("v/Dash.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"dash\") public class Dash extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalEdges() >= 1);
        assertTrue(r.toMermaid().contains("flowchart"));
    }

    @Test
    void vaadinAnalyzer_coversMissingBranches() throws Exception {
        write("v/V.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.router.Route;
            import javax.annotation.security.RolesAllowed;
            @Route(value="v")
            @RolesAllowed("ADMIN")
            public class V extends VerticalLayout {
              private Grid<String> grid;
              private Binder<String> binder;
              private Button b = new Button();
              public V(@org.springframework.beans.factory.annotation.Autowired Svc svc) {
                grid = new Grid<>(String.class);
                binder = new Binder<>(String.class);
                add(b);
              }
            }
            class Svc {}
            """);
        VaadinModel m = new VaadinAnalyzer().analyze(root.resolve("v"));
        assertFalse(m.views().isEmpty());
    }
}
