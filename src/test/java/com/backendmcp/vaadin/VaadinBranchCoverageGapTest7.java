package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest7 {
    @TempDir Path root;
    private Path write(String rel, String content) throws Exception {
        Path p = root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p, content); return p;
    }

    @Test
    void styleAnalyzer_handlesMorePatterns() throws Exception {
        write("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route(value = "s")
            public class S extends VerticalLayout {
              public S() {
                getStyle().set("background", "var(--lumo-base-color)");
                getStyle().set("color", "black");
                getStyle().set("border", "none");
                getStyle().set("box-shadow", "0 0 1px #000");
                Button b = new Button();
                b.setWidth("auto");
                b.setHeight("50%");
                b.setMinWidth("var(--lumo-size-m)");
                b.setMaxWidth("100px");
                b.getStyle().set("padding", "10px 20px");
                b.getStyle().set("margin", "5px 10px");
                b.getStyle().set("border-radius", "50%");
                b.addClassName("styled");
                add(b);
              }
            }
            """);
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertFalse(r.toSummary().isBlank());
    }

    @Test
    void accessibilityAnalyzer_handlesFieldInitializersAndRoles() throws Exception {
        write("v/A.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.PasswordField;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route
            public class A extends VerticalLayout {
              private Button iconBtn = new Button(new Icon());
              private Image img = new Image("a.png", "");
              private TextField tf = new TextField();
              private PasswordField pf = new PasswordField();
              public A() {
                add(iconBtn, img, tf, pf);
                tf.setAriaLabel("name");
                pf.setLabel("Password");
              }
            }
            """);
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutAnalyzer_handlesFieldInitializersAndSetSize() throws Exception {
        write("v/L.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("l")
            public class L extends VerticalLayout {
              private HorizontalLayout hl = new HorizontalLayout();
              private Button b = new Button();
              {
                hl.add(b);
                hl.add(new Icon());
              }
              public L() {
                hl.setWidthFull();
                hl.setHeightFull();
                hl.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.START);
                add(hl);
              }
            }
            """);
        VaadinLayoutReport r = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutFixer_handlesCtorAndInitializerBlocks() throws Exception {
        write("v/F.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("f")
            public class F extends VerticalLayout {
              private Button b = new Button();
              {
                b.setWidth("10px");
              }
              public F() {
                b.setHeight("20px");
                add(b);
              }
            }
            """);
        VaadinLayoutFixResult r = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void userFlowAnalyzer_handlesAnchorFieldsAndCtorNav() throws Exception {
        write("v/A.java", """
            package v;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              private Anchor b = new Anchor("/b", "B");
              private Anchor ext = new Anchor("https://ext", "E");
              public A() {
                add(b, ext);
                b.setHref("/c");
              }
            }
            """);
        write("v/B.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        write("v/C.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.toMermaid().contains("-->"));
    }

    @Test
    void navigationAnalyzer_coversMorePatterns() throws Exception {
        write("v/A.java", """
            package v;
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.component.applayout.DrawerToggle;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("a")
            public class A extends AppLayout {
              public A() {
                addToNavbar(new DrawerToggle(), new RouterLink("Home", Home.class));
                addToDrawer(new RouterLink("Dash", Dash.class));
              }
            }
            """);
        write("v/Home.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"\") public class Home extends VerticalLayout {}");
        write("v/Dash.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"dash\") public class Dash extends VerticalLayout {}");
        NavigationReport r = new NavigationAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalPages() >= 1);
    }
}
