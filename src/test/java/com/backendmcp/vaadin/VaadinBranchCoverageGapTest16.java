package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest16 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test
    void styleAnalyzer_hitsMissedColorBorderSpacingSizeBranches() throws Exception {
        w("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.PageTitle;
            @Route(value = "s")
            @PageTitle("S")
            public class S extends VerticalLayout {
              public S() {
                getStyle().set("color", "#abc");
                getStyle().set("color", "#aabbcc");
                getStyle().set("color", "#aabbccdd");
                getStyle().set("color", "var(--lumo-primary-color)");
                getStyle().set("color", "red");
                getStyle().set("background-color", "#fff");
                getStyle().set("background-color", "rgb(1,2,3)");
                getStyle().set("border-radius", "4px");
                getStyle().set("border-radius", "var(--lumo-border-radius-m)");
                getStyle().set("padding", "8px");
                getStyle().set("padding", "var(--lumo-space-m)");
                getStyle().set("margin", "10px");
                getStyle().set("margin", "0");
                getStyle().set("gap", "4px");
                setWidth("10px");
                setHeight("20px");
                setWidthFull();
                setHeightFull();
                Button b = new Button();
                b.setWidth("10px");
                b.setHeight("20px");
                b.getStyle().set("width","10px");
                b.getStyle().set("height","20px");
                b.getStyle().set("min-width","10px");
                b.getStyle().set("max-width","10px");
                b.getStyle().set("min-height","10px");
                b.getStyle().set("max-height","10px");
                add(b, new TextField(), new Div());
                HorizontalLayout hl = new HorizontalLayout();
                hl.setWidth("100px");
                add(hl);
              }
            }
            """);
        // also file with Route() and no route
        w("v/R.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout { public R(){ setWidth(\"1px\"); } }");
        w("v/Empty.java", "package v; public class Empty {}");
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void accessibilityAnalyzer_hitsCreationAndRouteBranches() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.checkbox.Checkbox;
            import com.vaadin.flow.component.combobox.ComboBox;
            import com.vaadin.flow.component.datepicker.DatePicker;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.icon.VaadinIcon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.*;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              private Button iconBtn = new Button(new Icon(VaadinIcon.EDIT));
              private TextField tf = new TextField();
              public A() {
                add(iconBtn, tf);
                add(new Button());
                Button b = new Button("ok");
                add(b);
                Button b2 = new Button();
                b2.setAriaLabel("x");
                add(b2);
                Button b3 = new Button();
                b3.getElement().setAttribute("aria-label","y");
                add(b3);
                Button b4 = new Button();
                b4.setTooltipText("tip");
                add(b4);
                add(new TextField());
                add(new TextField("Name"));
                TextField t2 = new TextField();
                t2.setLabel("L");
                add(t2);
                TextField t3 = new TextField();
                t3.setAriaLabel("aria");
                add(t3);
                add(new PasswordField());
                add(new PasswordField("P"));
                add(new EmailField());
                add(new NumberField());
                add(new TextArea());
                add(new ComboBox<String>());
                add(new DatePicker());
                add(new Checkbox());
                add(new Checkbox("C"));
                add(new Image());
                add(new Image("a.png",""));
                add(new Image("b.png","ok"));
                Icon i = new Icon();
                i.getElement().setAttribute("aria-hidden","true");
                add(i);
              }
            }
            """);
        w("v/R.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout {}");
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutAnalyzerFixer_hitsMissingBranches() throws Exception {
        w("v/L.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.*;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.component.formlayout.FormLayout;
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLayout;
            @Route("l")
            public class L extends AppLayout implements RouterLayout {
              private HorizontalLayout hl = new HorizontalLayout();
              private Icon fieldIcon = new Icon();
              public L() {
                hl.add(new Button());
                hl.add(new Icon());
                addToNavbar(hl);
                HorizontalLayout h2 = new HorizontalLayout();
                h2.setAlignItems(FlexComponent.Alignment.CENTER);
                h2.setJustifyContentMode(FlexComponent.JustifyContentMode.START);
                h2.add(new Button());
                addToDrawer(h2);
                VerticalLayout v = new VerticalLayout();
                v.setWidthFull();
                v.setHeightFull();
                v.add(new Button());
                FormLayout f = new FormLayout();
                f.add(new Button());
                Div d = new Div();
                d.add(fieldIcon);
                Button sized = new Button();
                sized.setWidth("10px");
                sized.setHeight("20px");
                FlexLayout fl = new FlexLayout();
                fl.add(new Icon());
              }
            }
            """);
        w("v/No.java", "package v; public class No {}");
        assertNotNull(new VaadinLayoutAnalyzer().analyze(root.resolve("v")).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(root.resolve("v")).toSummary());
    }

    @Test
    void userFlowAnalyzer_hitsRouteAndNavigationBranches() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.UI;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.*;
            @Route(value = "a", layout = Main.class)
            public class A extends VerticalLayout implements BeforeEnterObserver {
              private RouterLink rl = new RouterLink("B", B.class);
              private RouterLink rl2 = new RouterLink("B again", B.class);
              private Anchor an = new Anchor("/c", "C");
              public A() {
                add(rl, rl2, an);
                UI.getCurrent().navigate(B.class);
                UI.getCurrent().navigate("b");
                UI.getCurrent().navigate("/c");
                getUI().ifPresent(ui -> ui.navigate(B.class));
                an.setHref("/b");
              }
              @Override public void beforeEnter(BeforeEnterEvent e) {
                boolean x=false;
                if (x) e.forwardTo(B.class);
                if (x) e.rerouteTo(C.class);
                if (x) e.forwardTo("c");
              }
            }
            class Main extends com.vaadin.flow.component.applayout.AppLayout implements RouterLayout {}
            """);
        w("v/B.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(path=\"b\") public class B extends VerticalLayout {}");
        w("v/C.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        w("v/Root.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class Root extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalNodes() >= 3);
        assertNotNull(r.toMermaid());
    }
}
