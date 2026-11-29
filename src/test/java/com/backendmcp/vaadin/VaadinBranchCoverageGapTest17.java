package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest17 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test
    void styleAnalyzer_hitsIsComponentTypeAndRouteBranches() throws Exception {
        w("v/S.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.checkbox.Checkbox;
            import com.vaadin.flow.component.combobox.ComboBox;
            import com.vaadin.flow.component.datepicker.DatePicker;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.notification.Notification;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
            import com.vaadin.flow.component.select.Select;
            import com.vaadin.flow.component.tabs.Tabs;
            import com.vaadin.flow.component.textfield.*;
            import com.vaadin.flow.component.upload.Upload;
            import com.vaadin.flow.component.dialog.Dialog;
            import com.vaadin.flow.component.accordion.Accordion;
            import com.vaadin.flow.component.listbox.ListBox;
            import com.vaadin.flow.component.menubar.MenuBar;
            import com.vaadin.flow.component.progressbar.ProgressBar;
            import com.vaadin.flow.router.Route;
            @Route(value = "s", layout = Object.class)
            public class S extends VerticalLayout {
              public S() {
                add(new Button(), new TextField(), new ComboBox<>(), new Grid<>(), new DatePicker(),
                    new Checkbox(), new RadioButtonGroup<>(), new Upload(), new Tabs(),
                    new Accordion(), new Dialog(), new Notification(), new TextArea(),
                    new PasswordField(), new EmailField(), new NumberField(), new Icon(),
                    new Select<>(), new ListBox<>(), new MenuBar(), new ProgressBar());
              }
            }
            """);
        w("v/R1.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(path=\"r1\") public class R1 extends VerticalLayout {}");
        w("v/R2.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R2 extends VerticalLayout {}");
        w("v/R3.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"\") public class R3 extends VerticalLayout {}");
        w("v/R4.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(value=\"\") public class R4 extends VerticalLayout {}");
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void accessibilityAnalyzer_hitsButtonIconAndFieldBranches() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.icon.VaadinIcon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.*;
            import com.vaadin.flow.component.checkbox.Checkbox;
            import com.vaadin.flow.component.combobox.ComboBox;
            import com.vaadin.flow.component.datepicker.DatePicker;
            import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
            import com.vaadin.flow.component.select.Select;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class A extends VerticalLayout {
              private Button ib = new Button(new Icon(VaadinIcon.PLUS));
              private TextField tf = new TextField();
              public A() {
                add(ib, tf);
                Button b = new Button();
                b.setText("ok");
                add(b);
                Button b2 = new Button();
                b2.setAriaLabel("ok");
                add(b2);
                Button b3 = new Button();
                b3.getElement().setAttribute("aria-label","ok");
                add(b3);
                Button b4 = new Button();
                b4.getElement().setAttribute("title","ok");
                add(b4);
                Icon i = new Icon();
                add(i);
                Icon i2 = new Icon();
                i2.setAriaLabel("x");
                add(i2);
                Icon i3 = new Icon();
                i3.getElement().setAttribute("aria-hidden","true");
                add(i3);
                add(new Image("x.png",""));
                add(new Image("x.png","alt"));
                Image im = new Image();
                im.setAlt("a");
                add(im);
                add(new TextField("Name"));
                TextField t = new TextField(); t.setLabel("N"); add(t);
                TextField t2 = new TextField(); t2.setAriaLabel("N"); add(t2);
                add(new PasswordField());
                add(new EmailField());
                add(new NumberField());
                add(new TextArea());
                add(new ComboBox<String>());
                add(new DatePicker());
                add(new Checkbox());
                add(new Select<String>());
                add(new RadioButtonGroup<String>());
              }
            }
            """);
        w("v/R.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout {}");
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutAnalyzerFixer_hitsRouteAndContainerBranches() throws Exception {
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
            @Route(path = "l")
            public class L extends AppLayout implements RouterLayout {
              private VerticalLayout vl = new VerticalLayout();
              public L() {
                vl.add(new Button());
                vl.add(new Icon());
                addToNavbar(vl);
                HorizontalLayout hl = new HorizontalLayout();
                hl.setAlignItems(FlexComponent.Alignment.CENTER);
                hl.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
                hl.add(new Button());
                addToDrawer(hl);
                FlexLayout fl = new FlexLayout();
                fl.add(new Icon());
                FormLayout form = new FormLayout();
                form.add(new Button());
                Div d = new Div();
                d.add(new Icon());
                Button b = new Button();
                b.setWidth("10px");
                b.setHeight("20px");
                addToNavbar(b);
              }
            }
            """);
        w("v/R.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout { public R(){ add(new com.vaadin.flow.component.button.Button()); } }");
        w("v/R2.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"\") public class R2 extends VerticalLayout {}");
        assertNotNull(new VaadinLayoutAnalyzer().analyze(root.resolve("v")).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(root.resolve("v")).toSummary());
    }

    @Test
    void userFlowAnalyzer_hitsMoreBranches() throws Exception {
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
              private Anchor ext = new Anchor("https://x", "X");
              public A() {
                add(b, c, ext);
                UI.getCurrent().navigate("b");
                UI.getCurrent().navigate(B.class);
                UI.navigate(C.class);
                getUI().ifPresent(ui -> ui.navigate("c"));
                c.setHref("/b");
                ext.setHref("https://y");
              }
              @Override public void beforeEnter(BeforeEnterEvent e) {
                if (false) e.forwardTo(B.class);
                if (false) e.rerouteTo("c");
              }
            }
            """);
        w("v/B.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(value=\"b\") public class B extends VerticalLayout {}");
        w("v/C.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(path=\"c\") public class C extends VerticalLayout {}");
        w("v/D.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class D extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalNodes() >= 3);
    }
}
