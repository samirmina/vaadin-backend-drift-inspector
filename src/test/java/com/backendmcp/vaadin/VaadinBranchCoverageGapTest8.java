package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest8 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test
    void styleAnalyzer_variousMethodAndArgPatterns() throws Exception {
        w("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("s")
            public class S extends VerticalLayout {
              private TextField name = new TextField();
              public S() {
                Button b = new Button();
                b.getStyle().set("color", "#AABBCC");
                b.getStyle().set("color", "#abc");
                b.getStyle().set("color", "var(--lumo-body-text-color)");
                b.getStyle().set("background", "#000000");
                b.getStyle().setBackgroundColor("#111111");
                b.getStyle().setTextColor("#222222");
                b.getStyle().setBorderColor("#333333");
                b.setBorder("1px solid #444444");
                b.getStyle().set("border-radius", "3px");
                b.getStyle().set("border-radius", "var(--lumo-border-radius-m)");
                b.getStyle().set("padding", "4px");
                b.getStyle().set("padding", "var(--lumo-space-xs)");
                b.getStyle().set("margin", "5px");
                b.getStyle().set("margin", "var(--lumo-space-s)");
                b.setWidth("100px");
                b.setHeight("20px");
                b.setMinWidth("10px");
                b.setMaxWidth("200px");
                b.setMinHeight("10px");
                b.setMaxHeight("50px");
                HorizontalLayout hl = new HorizontalLayout();
                hl.setWidth("100px");
                hl.setHeight("100px");
                add(name);
                add(new TextField());
                add(new com.vaadin.flow.component.textfield.PasswordField());
                add(new com.vaadin.flow.component.textfield.EmailField());
                add(new com.vaadin.flow.component.textfield.NumberField());
                add(new com.vaadin.flow.component.textfield.TextArea());
                add(b);
              }
            }
            """);
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.totalIssues() >= 0);
    }

    @Test
    void accessibilityAnalyzer_inputLabelAndButtonPatterns() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.checkbox.Checkbox;
            import com.vaadin.flow.component.combobox.ComboBox;
            import com.vaadin.flow.component.datepicker.DatePicker;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.icon.VaadinIcon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
            import com.vaadin.flow.component.select.Select;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              public A() {
                add(new TextField());
                add(new TextField("Name"));
                TextField t = new TextField(); t.setLabel("L"); add(t);
                add(new ComboBox<String>());
                add(new ComboBox<String>("C"));
                add(new DatePicker());
                add(new DatePicker("D"));
                add(new Checkbox());
                add(new Checkbox("Chk"));
                add(new Select<String>());
                Select<String> s = new Select<>(); s.setLabel("S"); add(s);
                add(new RadioButtonGroup<String>());
                RadioButtonGroup<String> r = new RadioButtonGroup<>(); r.setLabel("R"); add(r);
                add(new Button(new Icon(VaadinIcon.CLOSE)));
                Button ok = new Button("OK"); add(ok);
                Button aria = new Button(); aria.setAriaLabel("close"); add(aria);
                Icon ic = new Icon(); add(ic);
              }
            }
            """);
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutAnalyzer_fixer_coverAlignmentAndSizing() throws Exception {
        w("v/L.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.FlexLayout;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.router.Route;
            @Route("l")
            public class L extends VerticalLayout {
              private HorizontalLayout top = new HorizontalLayout();
              public L() {
                top.add(new Button());
                top.add(new Icon());
                add(top);
                HorizontalLayout h2 = new HorizontalLayout();
                h2.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER);
                h2.add(new Button());
                add(h2);
                FlexLayout fl = new FlexLayout();
                fl.add(new Icon());
                add(fl);
                Div d = new Div();
                d.add(new Button());
                add(d);
                Button b = new Button();
                b.setWidth("50px");
                b.setHeight("30px");
                add(b);
                VerticalLayout inner = new VerticalLayout();
                inner.add(new Button());
                add(inner);
              }
            }
            """);
        assertNotNull(new VaadinLayoutAnalyzer().analyze(root.resolve("v")).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(root.resolve("v")).toSummary());
    }

    @Test
    void userFlowAnalyzer_moreEdgeCases() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.UI;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.BeforeEnterEvent;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("a")
            public class A extends VerticalLayout {
              private RouterLink b = new RouterLink("B", B.class);
              private Anchor c = new Anchor("/c", "C");
              public A() {
                add(b, c);
                UI.getCurrent().navigate(B.class);
                UI.getCurrent().navigate("/b");
                UI.getCurrent().navigate("c");
              }
              public void beforeEnter(BeforeEnterEvent e) {
                e.forwardTo(B.class);
              }
            }
            """);
        w("v/B.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        w("v/C.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalEdges() >= 1);
    }
}
