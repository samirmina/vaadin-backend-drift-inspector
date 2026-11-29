package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest11 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test void styleAnalyzer_hexAndThemeBranches() throws Exception {
        w("v/S.java","package v; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"s\") public class S extends VerticalLayout { public S(){ Button b=new Button(); b.getStyle().set(\"color\",\"#ab\"); b.getStyle().set(\"color\",\"#aabbcc\"); b.getStyle().set(\"color\",\"#AABBCCDD\"); b.getStyle().set(\"background-color\",\"transparent\"); b.getStyle().set(\"border-radius\",\"0px\"); b.getStyle().set(\"padding\",\"1px\"); b.getStyle().set(\"margin\",\"2px\"); b.setWidth(\"3px\"); b.setHeight(\"4px\"); b.getStyle().set(\"width\",\"10%\"); b.getStyle().set(\"height\",\"10%\"); add(b); } }");
        assertNotNull(new VaadinStyleAnalyzer().analyze(root.resolve("v")).toSummary());
    }

    @Test void accessibilityAnalyzer_textAndAriaCombinations() throws Exception {
        w("v/A.java","package v; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.component.icon.*; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.component.textfield.TextField; import com.vaadin.flow.component.html.Image; import com.vaadin.flow.router.Route; @Route(\"a\") public class A extends VerticalLayout { public A(){ Button b=new Button(); b.setIcon(new Icon(VaadinIcon.CHECK)); add(b); Button b2=new Button(\"Ok\"); add(b2); Button b3=new Button(); b3.setAriaLabel(\"a\"); add(b3); TextField t=new TextField(); add(t); TextField t2=new TextField(); t2.setLabel(\"N\"); add(t2); Image im=new Image(\"i.png\",\" \"); add(im); Image im2=new Image(\"i.png\",\"alt\"); add(im2); } }");
        assertNotNull(new VaadinAccessibilityAnalyzer().analyze(root.resolve("v")).toSummary());
    }

    @Test void layoutAnalyzerFixer_iconAndAlignment() throws Exception {
        w("v/L.java","package v; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.component.icon.Icon; import com.vaadin.flow.component.orderedlayout.*; import com.vaadin.flow.router.Route; @Route(\"l\") public class L extends VerticalLayout { public L(){ HorizontalLayout h=new HorizontalLayout(); h.add(new Icon()); h.add(new Button()); add(h); VerticalLayout v=new VerticalLayout(); v.add(new Icon()); v.setAlignItems(FlexComponent.Alignment.CENTER); add(v); Button b=new Button(); b.setWidth(\"99px\"); b.setHeight(\"11px\"); add(b); } }");
        assertNotNull(new VaadinLayoutAnalyzer().analyze(root.resolve("v")).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(root.resolve("v")).toSummary());
    }

    @Test void userFlowAnalyzer_forwardToAndNavigateVariants() throws Exception {
        w("v/A.java","package v; import com.vaadin.flow.component.UI; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.*; @Route(\"a\") public class A extends VerticalLayout implements BeforeEnterObserver { public A(){ UI.getCurrent().navigate(\"b\"); UI.getCurrent().navigate(B.class); } @Override public void beforeEnter(BeforeEnterEvent e){ e.rerouteTo(B.class); e.forwardTo(\"c\"); } }");
        w("v/B.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        w("v/C.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r=new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toMermaid());
    }
}
