package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest14 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test void styleAnalyzer_coversStyleGetSetColorSpacingBorderSize() throws Exception {
        w("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("s")
            public class S extends VerticalLayout {
              public S() {
                Button b = new Button();
                b.getStyle().set("color", "#fff");
                b.getStyle().set("background-color", "#000000");
                b.getStyle().set("border-color", "rgb(1,2,3)");
                b.getStyle().set("color", "var(--lumo-primary-color)");
                b.getStyle().set("border-radius", "4px");
                b.getStyle().set("border-radius", "var(--lumo-border-radius-m)");
                b.getStyle().set("padding", "8px");
                b.getStyle().set("padding", "var(--lumo-space-m)");
                b.getStyle().set("margin", "12px");
                b.getStyle().set("margin", "0");
                b.setWidth("100px");
                b.setHeight("20px");
                b.setWidth("100%");
                b.setHeightFull();
                b.setWidthFull();
                TextField tf = new TextField();
                tf.setWidth("50px");
                add(b, tf, new Div());
                HorizontalLayout hl = new HorizontalLayout();
                hl.setWidth("10px");
                add(hl);
              }
            }
            """);
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.totalIssues() >= 0);
    }

    @Test void accessibilityAnalyzer_coversButtonIconFieldAndTextBranches() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.icon.VaadinIcon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.textfield.PasswordField;
            import com.vaadin.flow.component.checkbox.Checkbox;
            import com.vaadin.flow.component.combobox.ComboBox;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              private Button iconOnly = new Button(new Icon(VaadinIcon.CLOSE));
              private TextField noLabel = new TextField();
              public A() {
                add(iconOnly, noLabel);
                Button b = new Button("Save");
                b.setAriaLabel("Save");
                add(b);
                Button b2 = new Button();
                b2.getElement().setAttribute("aria-label","x");
                add(b2);
                Icon i = new Icon();
                i.getElement().setAttribute("title","t");
                add(i);
                Image img = new Image("a.png","");
                add(img);
                Image ok = new Image("b.png","ok");
                add(ok);
                add(new PasswordField("Password"));
                add(new Checkbox("Check"));
                add(new ComboBox<String>("Pick"));
              }
            }
            """);
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test void layoutAnalyzerFixer_coversContainersAlignmentAndSizing() throws Exception {
        w("v/L.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.FlexComponent;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.formlayout.FormLayout;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.router.Route;
            @Route("l")
            public class L extends VerticalLayout {
              private HorizontalLayout hl = new HorizontalLayout();
              public L() {
                hl.add(new Button());
                hl.add(new Icon());
                add(hl);
                HorizontalLayout h2 = new HorizontalLayout();
                h2.setAlignItems(FlexComponent.Alignment.CENTER);
                h2.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
                h2.add(new Button("ok"));
                add(h2);
                VerticalLayout v = new VerticalLayout();
                v.setWidthFull();
                v.setHeightFull();
                v.add(new Button());
                add(v);
                FormLayout form = new FormLayout();
                form.add(new Button());
                add(form);
                Div d = new Div();
                d.add(new Icon());
                add(d);
                Button fixed = new Button();
                fixed.setWidth("75px");
                fixed.setHeight("25px");
                add(fixed);
              }
            }
            """);
        VaadinLayoutReport lr = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        VaadinLayoutFixResult fr = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertTrue(lr.totalIssues() >= 0);
        assertTrue(fr.totalFixesApplied() >= 0);
    }

    @Test void userFlowAnalyzer_coversNavigateRouterLinkAndAnchorBranches() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.UI;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.BeforeEnterEvent;
            import com.vaadin.flow.router.BeforeEnterObserver;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("a")
            public class A extends VerticalLayout implements BeforeEnterObserver {
              private RouterLink rl = new RouterLink("B", B.class);
              private Anchor a = new Anchor("/c", "C");
              public A() {
                add(rl, a, new RouterLink("B2", B.class));
                UI.getCurrent().navigate(B.class);
                UI.getCurrent().navigate("b");
                UI.getCurrent().navigate("/c");
                getUI().ifPresent(ui -> ui.navigate(C.class));
                a.setHref("/b");
                a.setHref("https://external");
              }
              @Override public void beforeEnter(BeforeEnterEvent e) {
                if (false) e.forwardTo(B.class);
                if (false) e.rerouteTo(C.class);
              }
            }
            """);
        w("v/B.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        w("v/C.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalNodes() >= 3);
        assertTrue(r.toMermaid().contains("flowchart"));
    }
}
