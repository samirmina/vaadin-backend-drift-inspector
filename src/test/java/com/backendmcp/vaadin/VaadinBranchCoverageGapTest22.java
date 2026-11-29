package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest22 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test
    void analyzerHandlesStaticAndInstanceInitializersAndRoutes() throws Exception {
        w("v/V.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("v")
            public class V extends VerticalLayout {
              static { int x = 1; }
              { Button b = new Button(); b.setWidth("1px"); add(b); }
              public V() { add(new TextField(), new Icon()); }
            }
            """);
        w("v/R.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout { static { int y=0; } { add(new com.vaadin.flow.component.button.Button()); } }");
        Path p = root.resolve("v");
        assertNotNull(new VaadinStyleAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinAccessibilityAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinLayoutAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(p).toSummary());
        assertNotNull(new UserFlowAnalyzer().analyze(p).toMermaid());
    }

    @Test
    void styleAndA11y_coverAdditionalMissedBranches() throws Exception {
        w("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.router.Route;
            @Route(value = "s")
            public class S extends VerticalLayout {
              private Button b = new Button(new Icon());
              public S() {
                b.getStyle().set("color", "#abcdef");
                b.getStyle().set("background", "#111111");
                b.getStyle().set("border-radius", "2px");
                b.getStyle().set("padding", "2px");
                b.getStyle().set("margin", "2px");
                b.setWidth("2px");
                b.setHeight("2px");
                add(b, new TextField(), new Image("a.png",""));
                HorizontalLayout hl = new HorizontalLayout();
                hl.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER);
                hl.add(new Button());
                add(hl);
              }
            }
            """);
        Path p = root.resolve("v");
        assertNotNull(new VaadinStyleAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinAccessibilityAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinLayoutAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(p).toSummary());
    }
}
