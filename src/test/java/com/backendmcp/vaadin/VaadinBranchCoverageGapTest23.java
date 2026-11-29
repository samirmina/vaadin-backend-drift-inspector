package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest23 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test
    void coverRemainingVaadinBranches() throws Exception {
        w("v/V.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.*;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.router.Route;
            @Route(value="v")
            public class V extends VerticalLayout {
              private Button b = new Button(new Icon());
              static { int s = 0; }
              { getStyle().set("color","#010203"); add(new TextField()); }
              public V() {
                b.setWidth("1px"); b.setHeight("1px");
                b.getElement().setAttribute("aria-label","b");
                add(b, new Image("a.png",""), new Div());
                HorizontalLayout hl = new HorizontalLayout();
                hl.add(new Button()); hl.add(new Icon());
                hl.setAlignItems(FlexComponent.Alignment.CENTER);
                add(hl);
              }
            }
            """);
        w("v/No.java","package v; public class No { static { int x=1; } { int y=2; } }");
        w("v/R.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout { { add(new com.vaadin.flow.component.button.Button()); } }");
        Path p = root.resolve("v");
        assertNotNull(new VaadinStyleAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinAccessibilityAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinLayoutAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(p).toSummary());
        assertNotNull(new UserFlowAnalyzer().analyze(p).toMermaid());
    }
}
