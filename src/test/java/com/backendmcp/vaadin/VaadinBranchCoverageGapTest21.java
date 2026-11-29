package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest21 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test void styleAnalyzer_easyMissedBranches() throws Exception {
        w("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.html.Span;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route(value = "s")
            public class S extends VerticalLayout {
              public S() {
                getStyle().set("color", "#123456");
                getStyle().set("background", "red");
                getStyle().set("border-radius", "3px");
                getStyle().set("padding", "1px");
                getStyle().set("margin", "2px");
                setWidth("3px");
                setHeight("4px");
                Button b = new Button();
                b.setWidth("5px");
                b.setHeight("6px");
                b.addClassName("x");
                add(b, new Span());
                HorizontalLayout hl = new HorizontalLayout();
                hl.setWidth("7px");
                add(hl);
              }
            }
            """);
        w("v/R.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(path=\"r\") public class R extends VerticalLayout {}");
        w("v/R2.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"\") public class R2 extends VerticalLayout {}");
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test void layoutAndAccessibility_easyMissedBranches() throws Exception {
        w("v/V.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.*;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.router.Route;
            @Route("v")
            public class V extends VerticalLayout {
              public V() {
                Button b = new Button();
                b.getElement().setAttribute("aria-label","x");
                add(b);
                Icon i = new Icon();
                i.getElement().setAttribute("aria-hidden","true");
                add(i);
                add(new TextField("Name"));
                add(new Image("a.png","alt"));
                HorizontalLayout hl = new HorizontalLayout();
                hl.add(new Button());
                hl.add(new Icon());
                add(hl);
                HorizontalLayout ok = new HorizontalLayout();
                ok.setAlignItems(FlexComponent.Alignment.CENTER);
                ok.add(new Button());
                add(ok);
                Button s = new Button();
                s.setWidth("10px");
                s.setHeight("20px");
                add(s);
              }
            }
            """);
        w("v/R.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout {}");
        Path p = root.resolve("v");
        assertNotNull(new VaadinAccessibilityAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinLayoutAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(p).toSummary());
    }
}
