package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest5 {
    @TempDir Path root;

    private Path write(String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
        return p;
    }

    @Test
    void styleAnalyzer_handlesVariedColorAndSpacingFormats() throws Exception {
        write("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("s")
            public class S extends VerticalLayout {
              public S() {
                Button b = new Button();
                b.getStyle().set("color", "#abc");
                b.getStyle().set("color", "#aabbccdd");
                b.getStyle().set("background", "#fff");
                b.getStyle().set("background-color", "red");
                b.getStyle().set("border", "1px solid #000");
                b.getStyle().set("border-color", "#112233");
                b.getStyle().set("border-radius", "0");
                b.getStyle().set("border-radius", "var(--lumo-border-radius)");
                b.getStyle().set("padding", "0px");
                b.getStyle().set("padding", "1rem");
                b.getStyle().set("padding", "var(--lumo-space-s)");
                b.getStyle().set("margin", "12px");
                b.getStyle().set("margin", "var(--lumo-space-m)");
                b.getStyle().set("gap", "8px");
                b.setWidth("10%");
                b.setHeight("auto");
                b.setMinHeight("0");
                b.setMaxWidth("100%");
                add(b);
              }
            }
            """);
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void accessibilityAnalyzer_handlesInputsImagesLinksAndAria() throws Exception {
        write("v/A.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              public A() {
                Image img = new Image("x.png", "");
                add(img);
                Image img2 = new Image();
                add(img2);
                Anchor a = new Anchor("http://x", "x");
                add(a);
                Anchor a2 = new Anchor();
                add(a2);
                TextField tf = new TextField();
                tf.setPlaceholder("name");
                add(tf);
                Button b = new Button();
                b.getElement().setAttribute("aria-label", "");
                add(b);
                Icon icon = new Icon();
                icon.getElement().setAttribute("aria-hidden","true");
                add(icon);
              }
            }
            """);
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutFixer_and_analyzer_handleRouterLayoutAndFields() throws Exception {
        write("v/Main.java", """
            package v;
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.RouterLayout;
            @com.vaadin.flow.router.Route("m")
            public class Main extends AppLayout implements RouterLayout {
              private VerticalLayout content = new VerticalLayout();
              public Main() {
                content.add(new Button());
                content.add(new Icon());
                content.setWidth("500px");
                addToNavbar(new Button());
              }
            }
            """);
        VaadinLayoutReport lr = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        VaadinLayoutFixResult fr = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(lr.toSummary());
        assertNotNull(fr.toSummary());
    }

    @Test
    void userFlowAnalyzer_handlesHrefFieldsAndSetHrefInInitializer() throws Exception {
        write("v/A.java", """
            package v;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              private Anchor internal = new Anchor("/b", "B");
              private Anchor external = new Anchor("https://example.com", "X");
              {
                internal.setHref("/c");
                external.setHref("https://nope");
              }
              public A() {
                add(internal, external);
              }
            }
            """);
        write("v/B.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        write("v/C.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalEdges() >= 1);
    }
}
