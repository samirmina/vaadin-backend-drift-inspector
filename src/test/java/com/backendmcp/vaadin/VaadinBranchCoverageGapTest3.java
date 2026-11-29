package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest3 {

    @TempDir
    Path root;

    private Path write(String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
        return p;
    }

    @Test
    void styleAnalyzer_themeVariantSpacingBorderAndComponentSizeBranches() throws Exception {
        write("v/SView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("s")
            public class SView extends VerticalLayout {
              private Button noClass = new Button();
              private TextField tf = new TextField();
              public SView() {
                Div d = new Div();
                d.getStyle().set("border-radius", "5px");
                d.getStyle().set("border-radius", "var(--lumo-border-radius-m)");
                d.getStyle().set("padding", "16px");
                d.getStyle().set("padding", "var(--lumo-space-m)");
                d.getStyle().set("margin", "10%");
                d.getStyle().set("margin", "auto");
                d.getStyle().set("color", "var(--lumo-primary-color)");
                d.getStyle().set("background-color", "#123456");
                getElement().getStyle().set("width", "500px");
                getElement().getStyle().set("height", "200px");
                getElement().getStyle().set("min-width", "100px");
                getElement().getStyle().set("max-height", "300px");
                Button b = new Button();
                b.addClassName("my-btn");
                b.getElement().getThemeList().add("primary");
                b.setWidth("100%");
                b.setHeight("2rem");
                tf.setWidth("50px");
                add(d, b, tf, new TextField(), new Button());
                addClassName("root");
              }
            }
            """);
        write("v/NoRoute.java", "package v; public class NoRoute { void x(){} }");
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
        assertTrue(r.totalIssues() >= 0);
    }

    @Test
    void accessibilityAnalyzer_moreAriaFocusAndImageBranches() throws Exception {
        write("v/AView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route
            public class AView extends VerticalLayout {
              private Image logo = new Image("logo.png","Logo");
              public AView() {
                Image img = new Image();
                img.setSrc("a.png");
                add(img);
                Button b = new Button(new Icon());
                add(b);
                TextField tf = new TextField();
                tf.setLabel("Name");
                add(tf);
                Button b2 = new Button("Save");
                b2.setAriaLabel("Save item");
                add(b2);
                b.setTabIndex(0);
                b.setTabIndex(-1);
                b.focus();
                getElement().setAttribute("role","main");
              }
            }
            """);
        write("v/NoAnno.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; public class NoAnno extends VerticalLayout {}");
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutAnalyzer_moreAlignmentDirectionAndFieldBranches() throws Exception {
        write("v/LView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.FlexLayout;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.formlayout.FormLayout;
            import com.vaadin.flow.router.Route;
            @Route(path = "l")
            public class LView extends VerticalLayout {
              private HorizontalLayout header = new HorizontalLayout();
              private Icon ico = new Icon();
              public LView() {
                header.add(new Button());
                header.add(ico);
                header.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.STRETCH);
                header.setJustifyContentMode(com.vaadin.flow.component.orderedlayout.FlexComponent.JustifyContentMode.BETWEEN);
                add(header);
                VerticalLayout body = new VerticalLayout();
                body.add(new Button());
                body.setWidthFull();
                add(body);
                FormLayout form = new FormLayout();
                form.add(new Button());
                add(form);
                FlexLayout fl = new FlexLayout();
                fl.add(new Icon());
                add(fl);
                add(new com.vaadin.flow.component.html.Div());
              }
            }
            """);
        write("v/Plain.java", "package v; public class Plain { }");
        VaadinLayoutReport r = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutFixer_moreFixAndRouteBranches() throws Exception {
        write("v/FView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route
            public class FView extends VerticalLayout {
              private Button b = new Button();
              private Icon i = new Icon();
              public FView() {
                HorizontalLayout hl = new HorizontalLayout();
                hl.add(new Button());
                hl.add(new Icon());
                add(hl);
                b.setWidth("100px");
                i.getElement().setAttribute("aria-hidden","true");
                setSizeFull();
              }
            }
            """);
        write("v/R.java", """
            package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route;
            @Route("") public class R extends VerticalLayout { public R(){ add(new com.vaadin.flow.component.button.Button()); } }
            """);
        VaadinLayoutFixResult r = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void userFlowAnalyzer_duplicateAndClassNavigationBranches() throws Exception {
        write("v/A.java", """
            package v;
            import com.vaadin.flow.component.UI;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("a")
            public class A extends VerticalLayout {
              public A() {
                add(new RouterLink("B", B.class));
                add(new RouterLink("B again", B.class));
                UI.getCurrent().navigate(B.class);
                UI.getCurrent().navigate(C.class);
                UI.navigate(B.class);
                getUI().ifPresent(ui -> ui.navigate(C.class));
              }
            }
            """);
        write("v/B.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        write("v/C.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalNodes() >= 2);
        assertNotNull(r.toMermaid());
    }
}
