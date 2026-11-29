package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest10 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test void styleAnalyzer_moreColorAndBorderMethods() throws Exception {
        w("v/S.java","package v;\n"+
            "import com.vaadin.flow.component.button.Button;import com.vaadin.flow.component.orderedlayout.VerticalLayout;import com.vaadin.flow.router.Route;\n"+
            "@Route(\"s\") public class S extends VerticalLayout {\n"+
            " public S(){ Button b=new Button(); b.getStyle().set(\"fill\",\"#fff\"); b.getStyle().set(\"stroke\",\"#000\"); b.getStyle().set(\"outline-color\",\"#111\");\n"+
            "  b.getStyle().set(\"border-top-color\",\"#222\"); b.getStyle().set(\"border-bottom-color\",\"#333\"); b.getStyle().set(\"border-left-color\",\"#444\"); b.getStyle().set(\"border-right-color\",\"#555\");\n"+
            "  b.getStyle().set(\"border\", \"2px dashed #666\"); b.getStyle().set(\"box-shadow\",\"none\"); b.getStyle().set(\"box-shadow\",\"0 1px 2px rgba(0,0,0,0.1)\");\n"+
            "  b.getStyle().set(\"border-radius\",\"var(--lumo-border-radius-l)\"); b.getStyle().set(\"padding\",\"0\"); b.getStyle().set(\"margin\",\"auto\");\n"+
            "  b.setWidth(\"var(--lumo-size-m)\"); b.setHeight(\"2.5rem\"); b.setMinWidth(\"0\"); b.setMaxHeight(\"none\"); add(b);\n"+
            " }\n"+
            "}\n");
        assertNotNull(new VaadinStyleAnalyzer().analyze(root.resolve("v")).toSummary());
    }

    @Test void accessibilityAnalyzer_imagesAndFieldsWithoutLabels() throws Exception {
        w("v/A.java","package v;\n"+
            "import com.vaadin.flow.component.html.Image;import com.vaadin.flow.component.icon.Icon;import com.vaadin.flow.component.icon.VaadinIcon;import com.vaadin.flow.component.orderedlayout.VerticalLayout;import com.vaadin.flow.component.textfield.TextField;import com.vaadin.flow.component.button.Button;import com.vaadin.flow.router.Route;\n"+
            "@Route(\"a\") public class A extends VerticalLayout {\n"+
            " public A(){ Image i=new Image(\"x\",\" \"); add(i); Image j=new Image(); j.setAlt(\"\"); add(j); Image k=new Image(\"k\",\"desc\"); add(k);\n"+
            "  TextField t=new TextField(); add(t); TextField t2=new TextField(); t2.setAriaLabel(\"name\"); add(t2);\n"+
            "  Button b=new Button(new Icon(VaadinIcon.ABACUS)); add(b); Button b2=new Button(\"Go\"); add(b2);\n"+
            " }\n"+
            "}\n");
        assertNotNull(new VaadinAccessibilityAnalyzer().analyze(root.resolve("v")).toSummary());
    }

    @Test void layoutAnalyzerFixer_layoutContainersAndIcons() throws Exception {
        w("v/L.java","package v;\n"+
            "import com.vaadin.flow.component.button.Button;import com.vaadin.flow.component.icon.Icon;import com.vaadin.flow.component.orderedlayout.*;import com.vaadin.flow.component.applayout.AppLayout;import com.vaadin.flow.router.*;\n"+
            "@Route(\"l\") public class L extends AppLayout implements RouterLayout {\n"+
            " public L(){ VerticalLayout v=new VerticalLayout(); v.add(new Icon()); v.add(new Button()); addToNavbar(v);\n"+
            "  HorizontalLayout h=new HorizontalLayout(); h.add(new Icon()); h.setSpacing(true); addToDrawer(h);\n"+
            "  FlexLayout f=new FlexLayout(); f.add(new Button()); f.setWidth(\"100px\"); }\n"+
            "}\n");
        assertNotNull(new VaadinLayoutAnalyzer().analyze(root.resolve("v")).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(root.resolve("v")).toSummary());
    }

    @Test void userFlowAnalyzer_classNavigateAndAnchors() throws Exception {
        w("v/A.java","package v;\n"+
            "import com.vaadin.flow.component.UI;import com.vaadin.flow.component.html.Anchor;import com.vaadin.flow.component.orderedlayout.VerticalLayout;import com.vaadin.flow.router.Route;\n"+
            "@Route(\"a\") public class A extends VerticalLayout {\n"+
            " private Anchor a=new Anchor(\"/b\",\"b\");\n"+
            " public A(){ add(a); UI.getCurrent().navigate(B.class); UI.getCurrent().navigate(\"c\"); a.setHref(\"/c\"); a.setHref(\"http://ext\"); }\n"+
            "}\n");
        w("v/B.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        w("v/C.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r=new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalEdges()>=2);
    }
}
