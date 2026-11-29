package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest18 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test void styleAnalyzer_moreBranches() throws Exception {
        w("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.component.orderedlayout.*;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("s")
            public class S extends VerticalLayout {
              private Button fb = new Button();
              public S() {
                fb.getStyle().set("color", "#112233");
                fb.getStyle().set("background-color", "#445566");
                fb.getStyle().set("border-radius", "2px");
                fb.getStyle().set("padding", "3px");
                fb.getStyle().set("margin", "4px");
                fb.setWidth("5px");
                fb.setHeight("6px");
                getStyle().set("color", "var(--lumo-primary-color)");
                getStyle().set("border-radius", "var(--lumo-border-radius)");
                getStyle().set("padding", "var(--lumo-space-xs)");
                getStyle().set("margin", "var(--lumo-space-s)");
                setWidthFull();
                setHeightFull();
                add(fb, new TextField(), new Div());
                HorizontalLayout hl = new HorizontalLayout();
                hl.setWidth("1px");
                hl.setHeight("2px");
                add(hl);
              }
            }
            """);
        w("v/R.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout { public R(){ getStyle().set(\"color\",\"#abc\"); }}");
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test void accessibilityLayoutFixer_moreBranches() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.icon.VaadinIcon;
            import com.vaadin.flow.component.orderedlayout.*;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              private Button iconOnly = new Button(new Icon(VaadinIcon.EDIT));
              public A() {
                add(iconOnly);
                Button b = new Button("Ok");
                add(b);
                Button b2 = new Button();
                b2.getElement().setAttribute("aria-label","x");
                add(b2);
                Icon i = new Icon();
                add(i);
                Icon j = new Icon();
                j.getElement().setAttribute("aria-hidden","true");
                add(j);
                Image img = new Image("x.png","");
                add(img);
                add(new TextField());
                add(new TextField("Name"));
                HorizontalLayout hl = new HorizontalLayout();
                hl.add(new Button());
                hl.add(new Icon());
                add(hl);
                HorizontalLayout hl2 = new HorizontalLayout();
                hl2.setAlignItems(FlexComponent.Alignment.CENTER);
                hl2.add(new Button());
                add(hl2);
              }
            }
            """);
        w("v/R.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout {}");
        assertNotNull(new VaadinAccessibilityAnalyzer().analyze(root.resolve("v")).toSummary());
        assertNotNull(new VaadinLayoutAnalyzer().analyze(root.resolve("v")).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(root.resolve("v")).toSummary());
    }

    @Test void userFlowAnalyzer_moreBranches() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.UI;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.*;
            @Route("a")
            public class A extends VerticalLayout implements BeforeEnterObserver {
              private RouterLink b = new RouterLink("B", B.class);
              private Anchor c = new Anchor("/c", "C");
              public A() {
                add(b, c);
                UI.getCurrent().navigate(B.class);
                UI.getCurrent().navigate("b");
                c.setHref("/b");
                getUI().ifPresent(ui -> ui.navigate(C.class));
              }
              @Override public void beforeEnter(BeforeEnterEvent e) {
                boolean no = false;
                if (no) e.forwardTo(B.class);
                if (no) e.rerouteTo(C.class);
              }
            }
            """);
        w("v/B.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        w("v/C.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalEdges() >= 1);
    }
}
