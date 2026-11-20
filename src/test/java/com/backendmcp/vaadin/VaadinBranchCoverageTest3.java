package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageTest3 {

    @TempDir
    Path root;

    private void java(String rel, String src) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, src);
    }

    @Test
    void userFlowAnalyzer_navigationBranches() throws Exception {
        java("v/HomeView.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                import com.vaadin.flow.router.RouterLink;
                import com.vaadin.flow.component.html.Anchor;
                import com.vaadin.flow.component.UI;
                @Route("")
                public class HomeView extends VerticalLayout {
                    private RouterLink known = new RouterLink("About", AboutView.class);
                    private RouterLink unknown = new RouterLink("Missing", MissingView.class);
                    private RouterLink shortLink = new RouterLink("X");
                    private Anchor anchor = new Anchor("/dash", "Dash");
                    private Anchor external = new Anchor("http://x", "Ext");
                    private Anchor noHref = new Anchor();
                    {
                        anchor.setHref("/dashboard");
                        external.setHref("https://example.com");
                        noHref.setHref("");
                    }
                    public HomeView() {
                        addToNavbar(known);
                        addToNavbar(unknown);
                        UI.getCurrent().navigate("about");
                        UI.getCurrent().navigate("/root");
                        UI.getCurrent().navigate("http://nope");
                        UI.getCurrent().navigate("");
                        anchor.setHref("dash2");
                        anchor.setHref("");
                        // duplicate edge should be suppressed
                        UI.getCurrent().navigate("about");
                    }
                    public void go() {
                        UI.getCurrent().navigate("other");
                        UI.getCurrent().navigate("other");
                        anchor.setHref("/dash");
                    }
                }
                """);
        java("v/AboutView.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route(value = "about")
                public class AboutView extends VerticalLayout {}
                """);
        java("v/RootView.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route(path = "root")
                public class RootView extends VerticalLayout {}
                """);
        java("v/Plain.java", "package v; public class Plain {}");

        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        assertNotNull(r.getNodes());
        assertNotNull(r.getEdges());
        assertFalse(r.getNodes().isEmpty());
    }

    @Test
    void vaadinAnalyzer_branches() throws Exception {
        java("v/AView.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.grid.Grid;
                import com.vaadin.flow.data.binder.Binder;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.textfield.TextField;
                import com.vaadin.flow.router.Route;
                import org.springframework.beans.factory.annotation.Autowired;
                @Route
                public class AView extends VerticalLayout {
                    @Autowired
                    private Svc svc;
                    private Binder<Dto> binder = new Binder<>(Dto.class);
                    private Grid<Dto> grid = new Grid<>(Dto.class);
                    private Button btn = new Button();
                    private TextField tf = new TextField();
                    public AView(Svc s2) { }
                    @Autowired
                    public AView(Svc s3, Repo r) { }
                }
                class Svc {}
                class Repo {}
                class Dto {}
                """);
        java("v/BView.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                import jakarta.inject.Inject;
                @Route("")
                public class BView extends VerticalLayout {
                    @Inject private Svc2 s;
                    public BView(@Inject Svc2 s2) {}
                }
                class Svc2 {}
                """);
        java("v/CView.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route("c")
                public class CView extends VerticalLayout {}
                """);
        java("v/Comp.java", """
                package v;
                import com.vaadin.flow.component.Component;
                public class Comp extends Component {}
                """);
        java("v/NoAnno.java", "package v; public class NoAnno { void x(){} }");

        VaadinModel m = new VaadinAnalyzer().analyze(root.resolve("v"));
        assertNotNull(m);
        assertNotNull(m.views());
        assertNotNull(m.components());
        assertNotNull(m.binders());
        assertNotNull(m.grids());
    }

    @Test
    void styleAnalyzer_moreBranches() throws Exception {
        java("v/S.java", """
                package v;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.combobox.ComboBox;
                import com.vaadin.flow.component.datepicker.DatePicker;
                import com.vaadin.flow.component.checkbox.Checkbox;
                import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
                import com.vaadin.flow.component.upload.Upload;
                import com.vaadin.flow.component.tabs.Tabs;
                import com.vaadin.flow.component.accordion.Accordion;
                import com.vaadin.flow.component.dialog.Dialog;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.component.textfield.TextField;
                import com.vaadin.flow.router.Route;
                @Route("s")
                public class S extends VerticalLayout {
                    public S() {
                        // quoted hex colors
                        getStyle().setColor("#00ff00");
                        getStyle().setBackgroundColor("#ffffff");
                        // border/spacing px quoted
                        getStyle().setBorder("4px");
                        getStyle().setPadding("0px");
                        getStyle().setMargin("100px");
                        // non-matching spacing arg
                        getStyle().setPadding(pxVar);
                        // component size on non-layout
                        Button b = new Button();
                        b.setWidth("75px");
                        b.setHeight("30px");
                        b.setWidth(pxVar);
                        // component size on layout scope should skip in component-size method (layout container)
                        setWidth("500px");
                        setHeight("300px");
                        HorizontalLayout hl = new HorizontalLayout();
                        hl.setWidth("1px");
                        // add input components to trigger MissingThemeVariant checks
                        add(new TextField());
                        add(new com.vaadin.flow.component.textfield.TextArea());
                        add(new com.vaadin.flow.component.textfield.PasswordField());
                        add(new com.vaadin.flow.component.textfield.EmailField());
                        add(new com.vaadin.flow.component.textfield.NumberField());
                        add(b);
                        // component creations for MissingCssClass on component types
                        new Button();
                        new TextField();
                        new ComboBox<String>();
                        new DatePicker();
                        new Checkbox();
                        new RadioButtonGroup<String>();
                        new Upload();
                        new Tabs();
                        new Accordion();
                        new Dialog();
                        new com.vaadin.flow.component.grid.Grid<String>();
                    }
                    String pxVar = "8px";
                }
                """);
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        assertFalse(r.issues().isEmpty());
    }

    @Test
    void accessibilityAnalyzer_moreBranches() throws Exception {
        java("v/A11y.java", """
                package v;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.html.Anchor;
                import com.vaadin.flow.router.Route;
                @Route("a")
                public class A11y extends VerticalLayout {
                    private Button fb = new Button();
                    private Icon fi = new Icon();
                    public A11y() {
                        // add args containing various strings for MissingAriaLabel
                        add(fb);
                        add(fi);
                        add(new Anchor());
                        add(new Button("ok"));
                        add(new com.vaadin.flow.component.html.NativeButton());
                        // color-only: error/Error/success/Success/warning/Warning
                        getStyle().setColor("Error");
                        getStyle().setBackgroundColor("error");
                        getStyle().setTextColor("Success");
                        addClassName("success");
                        setThemeName("Warning");
                        addClassName("warning");
                        addClassName("neutral");
                        // tab index
                        fb.setTabIndex(0);
                        fb.setTabIndex(5);
                        fb.setAutofocus(false);
                        fb.setEnabled(true);
                        // hardcoded component size on button, not layout
                        fb.setWidth("10px");
                        fb.setHeight("10px");
                        fb.setWidth(auto);
                        // on layout container scope (this) should not produce HardcodedComponentSize in that check
                        setWidth("10px");
                        setHeight("10px");
                    }
                    String auto = "auto";
                }
                """);
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        assertFalse(r.issues().isEmpty());
    }

    @Test
    void layoutAnalyzerAndFixer_moreBranches() throws Exception {
        java("v/L.java", """
                package v;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.component.formlayout.FormLayout;
                import com.vaadin.flow.component.html.Div;
                import com.vaadin.flow.component.tabs.Tabs;
                import com.vaadin.flow.component.applayout.AppLayout;
                import com.vaadin.flow.router.Route;
                @Route("l")
                public class L extends VerticalLayout {
                    private Icon icon = new Icon();
                    public L() {
                        setWidth("1px");
                        setHeight("2px");
                        setWidth("100%");
                        VerticalLayout v = new VerticalLayout();
                        v.add(new Button());
                        HorizontalLayout h = new HorizontalLayout();
                        h.add(icon);
                        FormLayout f = new FormLayout();
                        f.setWidth("3px");
                        Div d = new Div();
                        d.add(new Icon());
                        Tabs tabs = new Tabs();
                        add(tabs);
                        new VerticalLayout();
                        new HorizontalLayout();
                        new FormLayout();
                        new Div();
                        // icon string in add arg
                        add(new Icon());
                        add(icon);
                    }
                    void m() {
                        Div d = new Div();
                        d.add(new Button());
                    }
                }
                """);
        VaadinLayoutReport lr = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        assertNotNull(lr);
        VaadinLayoutFixResult fr = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(fr);
        assertFalse(fr.fixes().isEmpty());
    }

    @Test
    void vaadinAnalyzer_deeperBranches() throws Exception {
        java("v/D.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.grid.Grid;
                import com.vaadin.flow.data.binder.Binder;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.router.Route;
                import jakarta.annotation.security.RolesAllowed;
                import jakarta.annotation.security.PermitAll;
                import javax.annotation.security.DenyAll;
                @Route(value = "d")
                @RolesAllowed({"USER", "ADMIN"})
                public class D extends VerticalLayout {
                    private Grid<X> g = new Grid<>(X.class);
                    private Binder<X> b = new Binder<>(X.class);
                    private Button btn;
                    public D() {}
                }
                class X {}
                """);
        java("v/E.java", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route(path = "")
                public class E extends VerticalLayout {}
                """);
        VaadinModel m = new VaadinAnalyzer().analyze(root.resolve("v"));
        assertNotNull(m);
        assertNotNull(m.views());
    }
}
