package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest13 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test void styleAnalyzer_moreCallPatterns() throws Exception {
        w("v/S.java","package v; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"s\") public class S extends VerticalLayout { public S(){ Button b=new Button(); b.getStyle().set(\"color\",\"red\"); b.getStyle().set(\"background\",\"blue\"); b.getStyle().set(\"border\",\"solid\"); b.getStyle().set(\"box-shadow\",\"1px 1px\"); b.getStyle().set(\"outline\",\"none\"); b.getStyle().set(\"padding\",\"10%\"); b.getStyle().set(\"margin\",\"1em\"); b.getStyle().set(\"gap\",\"2rem\"); b.getStyle().set(\"font-size\",\"12px\"); b.setWidth(\"100%\"); b.setHeight(\"100%\"); b.setMinWidth(\"1px\"); b.setMaxWidth(\"2px\"); b.setMinHeight(\"3px\"); b.setMaxHeight(\"4px\"); add(b); } }");
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test void accessibilityAnalyzer_morePatterns() throws Exception {
        w("v/A.java","package v; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.component.icon.*; import com.vaadin.flow.component.html.Image; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.component.textfield.*; import com.vaadin.flow.router.Route; @Route(\"a\") public class A extends VerticalLayout { public A(){ add(new Button(new Icon(VaadinIcon.USER))); Button b=new Button(); b.getElement().setAttribute(\"title\",\"t\"); add(b); Image i=new Image(); i.setAlt(\"a\"); add(i); Image i2=new Image(); add(i2); TextField t=new TextField(); t.setPlaceholder(\"p\"); add(t); PasswordField p=new PasswordField(); p.setLabel(\"pw\"); add(p); EmailField e=new EmailField(); add(e); NumberField n=new NumberField(); add(n); TextArea ta=new TextArea(); add(ta); } }");
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test void layoutAnalyzerFixer_moreContainerCases() throws Exception {
        w("v/L.java","package v; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.component.icon.Icon; import com.vaadin.flow.component.orderedlayout.*; import com.vaadin.flow.component.html.Div; import com.vaadin.flow.router.Route; @Route(\"l\") public class L extends VerticalLayout { private HorizontalLayout hl=new HorizontalLayout(); public L(){ hl.add(new Icon()); hl.add(new Button()); add(hl); HorizontalLayout h2=new HorizontalLayout(); h2.setAlignItems(FlexComponent.Alignment.STRETCH); h2.add(new Button()); add(h2); FlexLayout fl=new FlexLayout(); fl.add(new Icon()); add(fl); Div d=new Div(); d.add(new Button()); add(d); Button b=new Button(); b.setWidth(\"77px\"); add(b); } }");
        assertNotNull(new VaadinLayoutAnalyzer().analyze(root.resolve("v")).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(root.resolve("v")).toSummary());
    }

    @Test void userFlowAnalyzer_routerAndAnchorCases() throws Exception {
        w("v/A.java","package v; import com.vaadin.flow.component.UI; import com.vaadin.flow.component.html.Anchor; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.*; @Route(\"a\") public class A extends VerticalLayout { private RouterLink rl=new RouterLink(\"B\", B.class); public A(){ add(rl); add(new Anchor(\"/c\",\"c\")); UI.getCurrent().navigate(\"b\"); UI.navigate(C.class); } }");
        w("v/B.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        w("v/C.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r=new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalNodes()>=3);
    }
}
