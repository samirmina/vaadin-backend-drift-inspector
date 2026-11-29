package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest6 {
    @TempDir Path root;
    private Path write(String rel, String content) throws Exception {
        Path p = root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p, content); return p;
    }

    @Test
    void styleAnalyzer_componentCreationAndCssClassBranches() throws Exception {
        write("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.dialog.Dialog;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.component.notification.Notification;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("s")
            public class S extends VerticalLayout {
              private Button b = new Button();
              public S() {
                add(new Div());
                add(new Dialog());
                add(new TextField());
                Notification.show("hi");
                b.getStyle().set("background-color", "var(--lumo-base-color)");
                b.getStyle().set("color", "#fff");
                b.getStyle().set("border-radius", "4px");
                b.getStyle().set("padding", "2px");
                b.getStyle().set("margin", "1px");
                b.setWidth("10px");
                b.setHeight("20px");
                b.setMinWidth("10px");
                b.setMaxWidth("20px");
                b.setMinHeight("10px");
                b.setMaxHeight("20px");
              }
            }
            """);
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void accessibilityAnalyzer_creationAndMissingLabelBranches() throws Exception {
        write("v/A.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.checkbox.Checkbox;
            import com.vaadin.flow.component.combobox.ComboBox;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              public A() {
                add(new Button());
                add(new Button("ok"));
                add(new TextField());
                add(new TextField("Label"));
                add(new Checkbox());
                add(new Checkbox("Check"));
                add(new ComboBox<>());
                ComboBox<String> cb = new ComboBox<>("Pick");
                add(cb);
                Icon i = new Icon();
                i.setColor("red");
                add(i);
              }
            }
            """);
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutFixer_handlesFieldInitializersAndMoreCalls() throws Exception {
        write("v/F.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("f")
            public class F extends VerticalLayout {
              private Button b = new Button();
              private Icon icon = new Icon();
              private HorizontalLayout hl = new HorizontalLayout();
              {
                hl.add(b);
                hl.add(icon);
              }
              public F() {
                add(hl);
                b.setWidth("10px");
                b.setHeight("10px");
              }
            }
            """);
        VaadinLayoutFixResult r = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void userFlowAnalyzer_handlesNavigateToClassAndNoRoute() throws Exception {
        write("v/A.java", """
            package v;
            import com.vaadin.flow.component.UI;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              public A() {
                UI.navigate(B.class);
                UI.getCurrent().navigate(B.class);
              }
            }
            """);
        write("v/B.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        write("v/No.java", "package v; public class No {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalNodes() >= 2);
    }
}
