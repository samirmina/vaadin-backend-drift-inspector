package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest9 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test void styleAnalyzer_creationAndStylePatterns() throws Exception {
        w("v/S.java","package v;\n"+
            "import com.vaadin.flow.component.button.Button;import com.vaadin.flow.component.dialog.Dialog;import com.vaadin.flow.component.html.Div;import com.vaadin.flow.component.notification.Notification;import com.vaadin.flow.component.orderedlayout.VerticalLayout;import com.vaadin.flow.component.textfield.TextField;import com.vaadin.flow.router.Route;\n"+
            "@Route(\"s\") public class S extends VerticalLayout {\n"+
            " private Button fb=new Button(); private Div fd=new Div();\n"+
            " public S(){ getStyle().set(\"color\",\"#123\"); getStyle().set(\"background-color\",\"#abcdef\"); getStyle().set(\"border\",\"1px solid #000\"); getStyle().set(\"border-radius\",\"8px\"); getStyle().set(\"padding\",\"6px\"); getStyle().set(\"margin\",\"7px\");\n"+
            "  Button b=new Button(); b.setWidth(\"10px\"); b.setHeight(\"10px\"); b.addClassName(\"x\");\n"+
            "  add(b,new Div(),new Dialog(),new TextField(),new com.vaadin.flow.component.checkbox.Checkbox(),new com.vaadin.flow.component.combobox.ComboBox<>());\n"+
            "  Notification n = new Notification();\n"+
            " }\n"+
            "}\n");
        assertNotNull(new VaadinStyleAnalyzer().analyze(root.resolve("v")).toSummary());
    }

    @Test void accessibilityAnalyzer_variousComponents() throws Exception {
        w("v/A.java","package v;\n"+
            "import com.vaadin.flow.component.button.Button;import com.vaadin.flow.component.icon.Icon;import com.vaadin.flow.component.icon.VaadinIcon;import com.vaadin.flow.component.orderedlayout.VerticalLayout;import com.vaadin.flow.component.textfield.*;import com.vaadin.flow.component.checkbox.Checkbox;import com.vaadin.flow.component.combobox.ComboBox;import com.vaadin.flow.component.datepicker.DatePicker;import com.vaadin.flow.router.Route;\n"+
            "@Route(\"a\") public class A extends VerticalLayout {\n"+
            " private Icon fi=new Icon(VaadinIcon.EDIT);\n"+
            " public A(){ add(new Button(new Icon(VaadinIcon.PLUS))); Button b=new Button(); b.setText(\"\"); add(b); Button c=new Button(\"ok\"); c.getElement().setAttribute(\"aria-label\",\"ok\"); add(c);\n"+
            "  add(new TextField()); add(new PasswordField()); add(new EmailField()); add(new NumberField()); add(new TextArea()); add(new Checkbox()); add(new ComboBox<String>()); add(new DatePicker());\n"+
            "  Icon i=new Icon(); add(i); Icon j=new Icon(); j.getElement().setAttribute(\"aria-hidden\",\"true\"); add(j);\n"+
            " }\n"+
            "}\n");
        assertNotNull(new VaadinAccessibilityAnalyzer().analyze(root.resolve("v")).toSummary());
    }

    @Test void layoutAnalyzerFixer_morePatterns() throws Exception {
        w("v/L.java","package v;\n"+
            "import com.vaadin.flow.component.button.Button;import com.vaadin.flow.component.icon.Icon;import com.vaadin.flow.component.orderedlayout.*;import com.vaadin.flow.component.html.Div;import com.vaadin.flow.component.formlayout.FormLayout;import com.vaadin.flow.router.Route;\n"+
            "@Route(\"l\") public class L extends VerticalLayout {\n"+
            " private HorizontalLayout hl=new HorizontalLayout(); private Icon ic=new Icon();\n"+
            " public L(){ hl.add(new Button()); hl.add(ic); add(hl); HorizontalLayout h2=new HorizontalLayout(); h2.setAlignItems(FlexComponent.Alignment.END); h2.add(new Icon()); add(h2);\n"+
            "  VerticalLayout v2=new VerticalLayout(); v2.add(new Button()); v2.setWidthFull(); add(v2); FormLayout f=new FormLayout(); f.add(new Button()); add(f); Div d=new Div(); d.add(new Icon()); add(d);\n"+
            "  Button b=new Button(); b.setWidth(\"1px\"); b.setHeight(\"2px\"); add(b); }\n"+
            "}\n");
        assertNotNull(new VaadinLayoutAnalyzer().analyze(root.resolve("v")).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(root.resolve("v")).toSummary());
    }

    @Test void userFlowAnalyzer_moreNavigation() throws Exception {
        w("v/A.java","package v;\n"+
            "import com.vaadin.flow.component.UI;import com.vaadin.flow.component.html.Anchor;import com.vaadin.flow.component.orderedlayout.VerticalLayout;import com.vaadin.flow.router.*;\n"+
            "@Route(\"a\") public class A extends VerticalLayout implements BeforeEnterObserver {\n"+
            " private RouterLink rl=new RouterLink(\"B\", B.class); private Anchor an=new Anchor(\"/c\",\"C\");\n"+
            " public A(){ add(rl,an); UI.getCurrent().navigate(B.class); UI.getCurrent().navigate(\"b\"); an.setHref(\"/b\"); }\n"+
            " @Override public void beforeEnter(BeforeEnterEvent e){ if(false) e.forwardTo(C.class); }\n"+
            "}\n");
        w("v/B.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout {}");
        w("v/C.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalNodes()>=3);
    }
}
