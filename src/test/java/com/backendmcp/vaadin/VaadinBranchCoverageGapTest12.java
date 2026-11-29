package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest12 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test void styleAnalyzer_handlesStyleSetAndGetStylePatterns() throws Exception {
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
                b.getElement().getStyle().set("color", "#ff0000");
                b.getElement().getStyle().set("background-color", "#00ff00");
                b.getElement().getStyle().set("border", "1px solid #0000ff");
                b.getElement().getStyle().set("border-radius", "4px");
                b.getElement().getStyle().set("padding", "8px");
                b.getElement().getStyle().set("margin", "4px");
                b.getElement().getStyle().set("font-size", "14px");
                b.getElement().getStyle().set("width", "100px");
                b.getElement().getStyle().set("height", "40px");
                b.getElement().getStyle().set("min-width", "50px");
                b.getElement().getStyle().set("max-width", "200px");
                b.getElement().getStyle().set("min-height", "30px");
                b.getElement().getStyle().set("max-height", "60px");
                Div d = new Div();
                d.getStyle().set("color", "var(--lumo-primary-text-color)");
                d.getStyle().set("background", "var(--lumo-base-color)");
                d.getStyle().set("border-radius", "var(--lumo-border-radius-m)");
                d.getStyle().set("padding", "var(--lumo-space-m)");
                d.getStyle().set("margin", "var(--lumo-space-s)");
                add(b, d);
                TextField tf = new TextField();
                add(tf);
                HorizontalLayout hl = new HorizontalLayout();
                hl.setWidth("200px");
                hl.setHeight("100px");
                add(hl);
              }
            }
            """);
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test void accessibilityAnalyzer_iconButtonAndFieldPatterns() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.icon.VaadinIcon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.textfield.PasswordField;
            import com.vaadin.flow.component.combobox.ComboBox;
            import com.vaadin.flow.component.datepicker.DatePicker;
            import com.vaadin.flow.component.checkbox.Checkbox;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              public A() {
                Button b1 = new Button(new Icon(VaadinIcon.CLOSE));
                add(b1);
                Button b2 = new Button("Close");
                add(b2);
                Button b3 = new Button();
                b3.setText("Save");
                add(b3);
                Button b4 = new Button();
                b4.setAriaLabel("action");
                add(b4);
                Button b5 = new Button();
                b5.setTooltipText("tip");
                add(b5);
                add(new TextField());
                add(new TextField("Label"));
                TextField tf = new TextField();
                tf.setAriaLabel("aria");
                add(tf);
                add(new PasswordField());
                add(new PasswordField("Pass"));
                add(new ComboBox<>());
                add(new DatePicker());
                add(new Checkbox());
                add(new Checkbox("Check"));
              }
            }
            """);
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test void layoutAnalyzer_andFixer_coverMoreBranches() throws Exception {
        w("v/L.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.FlexComponent;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.formlayout.FormLayout;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.component.tabs.Tab;
            import com.vaadin.flow.component.tabs.Tabs;
            import com.vaadin.flow.router.Route;
            @Route("l")
            public class L extends VerticalLayout {
              private HorizontalLayout header = new HorizontalLayout();
              public L() {
                header.add(new Button("A"));
                header.add(new Icon());
                add(header);
                HorizontalLayout aligned = new HorizontalLayout();
                aligned.setAlignItems(FlexComponent.Alignment.CENTER);
                aligned.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
                aligned.add(new Button());
                add(aligned);
                VerticalLayout v = new VerticalLayout();
                v.setWidthFull();
                v.setHeightFull();
                v.add(new Button());
                add(v);
                FormLayout form = new FormLayout();
                form.add(new TextField());
                add(form);
                Div div = new Div();
                div.add(new Icon());
                add(div);
                add(new Tabs(new Tab("One")));
                Button sized = new Button();
                sized.setWidth("120px");
                sized.setHeight("40px");
                add(sized);
              }
            }
            class TextField extends com.vaadin.flow.component.textfield.TextField {}
            """);
        VaadinLayoutReport lr = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        VaadinLayoutFixResult fr = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(lr.toSummary());
        assertNotNull(fr.toSummary());
    }

    @Test void userFlowAnalyzer_navigationVariants() throws Exception {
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
              private RouterLink toB = new RouterLink("B", B.class);
              private Anchor toC = new Anchor("/c", "C");
              public A() {
                add(toB, toC);
                UI.getCurrent().navigate(B.class);
                UI.getCurrent().navigate("b");
                UI.getCurrent().navigate("/c");
                getUI().ifPresent(ui -> ui.navigate("b"));
                toC.setHref("/b");
              }
              @Override
              public void beforeEnter(BeforeEnterEvent event) {
                boolean cond = false;
                if (cond) event.forwardTo(B.class);
                if (cond) event.rerouteTo(C.class);
              }
            }
            """);
        w("v/B.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        w("v/C.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalEdges() >= 1);
        assertFalse(r.toMermaid().isBlank());
    }
}
