package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageTest4 {

    @TempDir
    Path root;

    private void java(String name, String body) throws Exception {
        Path dir = root.resolve("v");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(name + ".java"), "package v;\n" + body);
    }

    @Test
    void style_nestedAndQuotedAndComponentTypes() throws Exception {
        java("S4", """
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.component.formlayout.FormLayout;
                import com.vaadin.flow.component.html.Div;
                import com.vaadin.flow.component.notification.Notification;
                import com.vaadin.flow.component.textfield.TextArea;
                import com.vaadin.flow.component.textfield.PasswordField;
                import com.vaadin.flow.component.textfield.EmailField;
                import com.vaadin.flow.component.textfield.NumberField;
                import com.vaadin.flow.component.timepicker.TimePicker;
                import com.vaadin.flow.component.checkbox.Checkbox;
                import com.vaadin.flow.component.select.Select;
                import com.vaadin.flow.component.listbox.ListBox;
                import com.vaadin.flow.component.treegrid.TreeGrid;
                import com.vaadin.flow.component.tree.Tree;
                import com.vaadin.flow.component.tabs.TabSheet;
                import com.vaadin.flow.component.splitlayout.SplitLayout;
                import com.vaadin.flow.component.menubar.MenuBar;
                import com.vaadin.flow.component.contextmenu.ContextMenu;
                import com.vaadin.flow.component.shared.Tooltip;
                import com.vaadin.flow.component.messages.MessageInput;
                import com.vaadin.flow.component.avatar.Avatar;
                import com.vaadin.flow.component.progressbar.ProgressBar;
                import com.vaadin.flow.component.orderedlayout.FlexLayout;
                import com.vaadin.flow.router.Route;
                @Route(layout = Object.class)
                public class S4 extends VerticalLayout {
                    public S4() {
                        if (true) {
                            getStyle().setColor("#fff");
                            getStyle().setBorderRadius("5px");
                            getStyle().setPadding("3px");
                            Button b = new Button();
                            b.setWidth("10px");
                        } else {
                            getStyle().setBackgroundColor("#000");
                        }
                        for (int i=0;i<1;i++) {
                            getStyle().setTextColor("#123456");
                            getStyle().setMargin("2px");
                        }
                        try {
                            getStyle().setBorderColor("#abcdef");
                            getStyle().setBorder("1px");
                        } catch (Exception e) {
                            getStyle().setFillColor("#654321");
                        }
                        // component creations covering isComponentType branches
                        new Icon();
                        new Avatar();
                        new ProgressBar();
                        new Notification();
                        new TextArea();
                        new PasswordField();
                        new EmailField();
                        new NumberField();
                        new TimePicker();
                        new Checkbox();
                        new Select<String>();
                        new ListBox<String>();
                        new TreeGrid<String>();
                        new TabSheet();
                        new SplitLayout();
                        new MenuBar();
                        new ContextMenu();
                        new MessageInput();
                        new Button();
                        // hardcoded on scoped layout var (scope contains VerticalLayout etc)
                        VerticalLayout vl = new VerticalLayout();
                        vl.setWidth("9px");
                        HorizontalLayout hl = new HorizontalLayout();
                        hl.setHeight("8px");
                        FormLayout fl = new FormLayout();
                        fl.setWidth("7px");
                        Div d = new Div();
                        d.setHeight("6px");
                        FlexLayout fx = new FlexLayout();
                        fx.setWidth("5px");
                        // add non-input component (no MissingThemeVariant)
                        add(new Button());
                    }
                }
                """);
        java("S4b", """
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route
                public class S4b extends VerticalLayout {
                    public S4b() {
                        getStyle().setStrokeColor("#abc");
                        getStyle().setPaddingBottom("1px");
                        getStyle().setPaddingLeft("1px");
                        getStyle().setPaddingRight("1px");
                        getStyle().setMarginTop("1px");
                        getStyle().setMarginBottom("1px");
                        getStyle().setMarginLeft("1px");
                        getStyle().setMarginRight("1px");
                    }
                }
                """);
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        assertTrue(r.issues().stream().anyMatch(i -> "HardcodedColor".equals(i.issueType())));
    }

    @Test
    void accessibility_nestedAndMoreBranches() throws Exception {
        java("A4", """
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.component.formlayout.FormLayout;
                import com.vaadin.flow.component.html.Div;
                import com.vaadin.flow.component.html.Anchor;
                import com.vaadin.flow.component.html.NativeButton;
                import com.vaadin.flow.router.Route;
                @Route(layout = Object.class)
                public class A4 extends VerticalLayout {
                    private Button fb = new Button();
                    private Icon fi = new Icon();
                    public A4() {
                        if (true) {
                            add(fb);
                            add(fi);
                            fb.setTabIndex(1);
                        }
                        for (int i=0;i<1;i++) {
                            add(new Anchor());
                            add(new NativeButton());
                            getStyle().setColor("error");
                        }
                        try {
                            getStyle().setBackgroundColor("Success");
                            getStyle().setTextColor("Warning");
                            addClassName("warning");
                            setThemeName("success");
                        } catch (Exception e) {}
                        // hardcoded size on non-layout field scope and direct
                        fb.setWidth("20px");
                        fb.setHeight("10px");
                        Button b2 = new Button();
                        b2.setWidth("5px");
                        // layout scopes skipped
                        setWidth("1px");
                        VerticalLayout vl = new VerticalLayout();
                        vl.setHeight("1px");
                        HorizontalLayout hl = new HorizontalLayout();
                        hl.setWidth("1px");
                        FormLayout fl = new FormLayout();
                        fl.setHeight("1px");
                        Div d = new Div();
                        d.setWidth("1px");
                    }
                }
                """);
        java("A4b", """
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route(path = "a4b")
                public class A4b extends VerticalLayout {
                    private Button b = new Button();
                    private Icon i = new Icon();
                    public A4b() { b.setAutofocus(true); b.setEnabled(false); }
                }
                """);
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        assertFalse(r.issues().isEmpty());
    }

    @Test
    void layout_nestedAndMoreBranches() throws Exception {
        java("L4", """
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.component.formlayout.FormLayout;
                import com.vaadin.flow.component.html.Div;
                import com.vaadin.flow.component.tabs.Tabs;
                import com.vaadin.flow.router.Route;
                @Route(layout = Object.class)
                public class L4 extends VerticalLayout {
                    private Icon fi = new Icon();
                    public L4() {
                        setWidth("1px");
                        setHeight(10);
                        if (true) {
                            VerticalLayout v = new VerticalLayout();
                            v.add(new Button());
                            v.setWidth("2px");
                        }
                        for (int i=0;i<1;i++) {
                            HorizontalLayout h = new HorizontalLayout();
                            h.add(fi);
                            h.setHeight("3px");
                        }
                        try {
                            FormLayout f = new FormLayout();
                            f.add(new Icon());
                            Tabs tabs = new Tabs();
                            Div d = new Div();
                        } catch (Exception e) {}
                        add(new Icon());
                    }
                    void m() {
                        if (true) { setWidth("4px"); }
                    }
                }
                """);
        VaadinLayoutReport r = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        VaadinLayoutFixResult f = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(f);
    }

    @Test
    void layoutFixer_nestedAndMoreBranches() throws Exception {
        java("F4", """
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.router.Route;
                @Route(layout = Object.class)
                public class F4 extends VerticalLayout {
                    private Button b = new Button();
                    private Icon i = new Icon();
                    public F4() {
                        if (true) {
                            setWidth("10px");
                            setHeight("20px");
                            VerticalLayout v = new VerticalLayout();
                            v.add(new Button());
                        }
                        for (int j=0;j<1;j++) {
                            HorizontalLayout h = new HorizontalLayout();
                            h.add(b);
                            Button b2 = new Button();
                            Icon i2 = new Icon();
                        }
                    }
                    void m() { setHeight("5px"); }
                }
                """);
        VaadinLayoutFixResult r = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(r);
        assertFalse(r.fixes().isEmpty());
    }

    @Test
    void userFlow_moreBranches() throws Exception {
        java("Home.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.UI;
                import com.vaadin.flow.component.html.Anchor;
                import com.vaadin.flow.router.Route;
                import com.vaadin.flow.router.RouterLink;
                @Route
                public class Home extends VerticalLayout {
                    private RouterLink a = new RouterLink("A", PageA.class);
                    private RouterLink b = new RouterLink("B");
                    private Anchor ext = new Anchor("http://e", "e");
                    private Anchor rel = new Anchor("rel", "r");
                    public Home() {
                        addToNavbar(a);
                        UI.getCurrent().navigate("a");
                        UI.getCurrent().navigate("/b");
                        UI.getCurrent().navigate("");
                        rel.setHref("z");
                    }
                }
                """);
        java("PageA.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route("")
                public class PageA extends VerticalLayout {}
                """);
        java("PageB.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route("b")
                public class PageB extends VerticalLayout {
                    public PageB() { }
                }
                """);
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
    }
}
