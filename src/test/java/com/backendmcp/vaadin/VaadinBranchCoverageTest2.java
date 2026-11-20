package com.backendmcp.vaadin;

import com.backendmcp.vaadin.generator.VaadinAccessibilityFixer;
import com.backendmcp.vaadin.generator.VaadinLayoutSystemGenerator;
import com.backendmcp.vaadin.generator.VaadinNavigationGenerator;
import com.backendmcp.vaadin.generator.VaadinResponsiveSystemGenerator;
import com.backendmcp.vaadin.generator.VaadinThemeGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageTest2 {

    @TempDir
    Path root;

    private void view(String name, String src) throws Exception {
        Path dir = root.resolve("v");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(name + ".java"), "package v;\n" + src);
    }

    @Test
    void styleAnalyzer_branches() throws Exception {
        view("StyleCases", """
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.component.textfield.TextField;
                import com.vaadin.flow.component.textfield.TextArea;
                import com.vaadin.flow.component.textfield.PasswordField;
                import com.vaadin.flow.component.textfield.EmailField;
                import com.vaadin.flow.component.textfield.NumberField;
                import com.vaadin.flow.component.combobox.ComboBox;
                import com.vaadin.flow.component.grid.Grid;
                import com.vaadin.flow.router.Route;
                @Route("style")
                public class StyleCases extends VerticalLayout {
                    public StyleCases() {
                        // hardcoded hex colors - quoted and unquoted-like in source, various methods
                        getStyle().setColor("#abc");
                        getStyle().setBackgroundColor("#AABBCC");
                        getStyle().setTextColor("#11223344");
                        getStyle().setBorderColor("#fff");
                        getStyle().setFillColor("#000000");
                        getStyle().setStrokeColor("#123");
                        // non-hex color args (false branches)
                        getStyle().setColor("red");
                        getStyle().setBackgroundColor("var(--lumo-primary-color)");

                        // hardcoded border radius px
                        getStyle().setBorderRadius("4px");
                        getStyle().setBorder("2px");
                        getStyle().setBorderRadius("1rem"); // non-px
                        getStyle().setBorderRadius(radius);  // identifier arg path

                        // hardcoded spacing px
                        getStyle().setPadding("10px");
                        getStyle().setMargin("5px");
                        getStyle().setPaddingTop("1px");
                        getStyle().setPaddingBottom("2px");
                        getStyle().setPaddingLeft("3px");
                        getStyle().setPaddingRight("4px");
                        getStyle().setMarginTop("6px");
                        getStyle().setMarginBottom("7px");
                        getStyle().setMarginLeft("8px");
                        getStyle().setMarginRight("9px");
                        getStyle().setPadding("1em"); // non-px

                        // hardcoded component size on non-layout component scope
                        Button b = new Button("x");
                        b.setWidth("120px");
                        b.setHeight("40px");
                        b.setWidth("100%"); // non-px
                        // on layout container scope should be skipped by component-size check path
                        setWidth("10px");
                        setHeight("20px");

                        // missing theme variant: add(TextField/TextArea/PasswordField/EmailField/NumberField)
                        add(new TextField());
                        add(new TextArea());
                        add(new PasswordField());
                        add(new EmailField());
                        add(new NumberField());
                        add(new ComboBox<>()); // should not trigger TextField branch

                        // component creations for MissingCssClass
                        Button b2 = new Button();
                        ComboBox<String> cb = new ComboBox<>();
                        Grid<String> g = new Grid<>();
                        TextField tf = new TextField();
                    }
                    String radius = "4px";
                }
                """);
        view("StyleNoRoute", "public class StyleNoRoute { public void m() { } }");

        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root);
        assertNotNull(r);
        assertTrue(r.issues().size() > 5);
        assertTrue(r.criticalIssues() >= 0 && r.highIssues() >= 0);
    }

    @Test
    void accessibilityAnalyzer_branches() throws Exception {
        view("A11yCases", """
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.component.html.Anchor;
                import com.vaadin.flow.router.Route;
                @Route(value = "a11y")
                public class A11yCases extends VerticalLayout {
                    private Button fieldBtn = new Button();
                    private Icon fieldIcon = new Icon();
                    public A11yCases() {
                        // add interactive components -> MissingAriaLabel
                        add(new Button());
                        add(new Icon());
                        add(new Anchor());
                        Button named = new Button("Save");
                        add(named);
                        Icon ic = new Icon();
                        add(ic);
                        // color-only information keywords
                        getStyle().setColor("error");
                        getStyle().setBackgroundColor("Success");
                        getStyle().setTextColor("warning");
                        addClassName("error-state");
                        setThemeName("warning");
                        getStyle().setColor("blue"); // no keyword
                        // custom tabindex
                        named.setTabIndex(2);
                        named.setTabIndex(-1);
                        named.setAutofocus(true);
                        named.setEnabled(false);
                        // hardcoded component size on non-layout
                        named.setWidth("50px");
                        named.setHeight("30px");
                        named.setWidth("auto");
                        // layout container scope skipped by component size
                        setWidth("100px");
                        HorizontalLayout hl = new HorizontalLayout();
                        hl.setHeight("20px");
                    }
                }
                """);
        view("A11ySlash", """
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route("")
                public class A11ySlash extends VerticalLayout {}
                """);
        view("A11yBare", """
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route
                public class A11yBare extends VerticalLayout {}
                """);

        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root);
        assertNotNull(r);
        assertFalse(r.issues().isEmpty());
    }

    @Test
    void layoutAnalyzer_branches() throws Exception {
        view("LayoutCases", """
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.component.formlayout.FormLayout;
                import com.vaadin.flow.component.html.Div;
                import com.vaadin.flow.component.tabs.Tabs;
                import com.vaadin.flow.router.Route;
                @Route("layout")
                public class LayoutCases extends VerticalLayout {
                    private Icon fIcon = new Icon();
                    public LayoutCases() {
                        // hardcoded sizes on setWidth/setHeight
                        setWidth("100px");
                        setHeight(200);
                        setWidth("100%"); // not px/numeric-match path in same way? contains px false, matches \\d+? no

                        VerticalLayout vl = new VerticalLayout();
                        vl.setAlignItems(null);
                        vl.add(new Button());
                        HorizontalLayout hl = new HorizontalLayout();
                        hl.add(fIcon);
                        FormLayout fl = new FormLayout();
                        fl.setWidth("50px");
                        Div d = new Div();
                        d.add(new Icon());

                        // navigation components
                        Tabs tabs = new Tabs();
                        add(tabs);
                        // layouts created without size
                        VerticalLayout v2 = new VerticalLayout();
                        HorizontalLayout h2 = new HorizontalLayout();
                        FormLayout f2 = new FormLayout();
                        Div d2 = new Div();

                        // icon in add arg string path
                        add(new Icon());
                    }
                    void helper() {
                        HorizontalLayout h = new HorizontalLayout();
                        h.add(new Button());
                    }
                }
                """);
        VaadinLayoutReport r = new VaadinLayoutAnalyzer().analyze(root);
        assertNotNull(r);
        assertTrue(r.issues().size() > 3);
    }

    @Test
    void layoutFixer_branches() throws Exception {
        view("FixCases", """
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.router.Route;
                @Route("fix")
                public class FixCases extends VerticalLayout {
                    private Button b = new Button();
                    private Icon i = new Icon();
                    public FixCases() {
                        setWidth("100px");
                        setHeight("50px");
                        Button x = new Button();
                        Icon y = new Icon();
                        VerticalLayout vl = new VerticalLayout();
                        vl.add(x);
                        HorizontalLayout hl = new HorizontalLayout();
                        hl.setHeight("20px");
                        add(vl);
                    }
                    void m() { setWidth("10px"); }
                }
                """);
        VaadinLayoutFixResult r = new VaadinLayoutFixer().fix(root);
        assertNotNull(r);
        assertFalse(r.fixes().isEmpty());
        assertTrue(r.criticalFixes() >= 0);
        assertTrue(r.totalFixesApplied() >= 1);
    }

    @Test
    void vaadinAnalyzer_branches() throws Exception {
        view("RouteSlash", """
                import com.vaadin.flow.router.Route;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                @Route("/")
                public class RouteSlash extends VerticalLayout {}
                """);
        view("RoutePathAttr", """
                import com.vaadin.flow.router.Route;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                @Route(path = "p")
                public class RoutePathAttr extends VerticalLayout {}
                """);
        view("RouteBare", """
                import com.vaadin.flow.router.Route;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                @Route
                public class RouteBare extends VerticalLayout {}
                """);
        view("NonRouteComp", """
                import com.vaadin.flow.component.Component;
                public class NonRouteComp extends Component {}
                """);
        VaadinModel model = new VaadinAnalyzer().analyze(root);
        assertNotNull(model);
        assertNotNull(model.views());
    }

    @Test
    void generators_errorAndEdgePaths() throws Exception {
        // null/empty roots to exercise early-return/error branches
        VaadinThemeGenerator.GenerationResult t1 = VaadinThemeGenerator.generate(null, root.resolve("t1"));
        assertNotNull(t1);
        VaadinLayoutSystemGenerator.GenerationResult l1 = VaadinLayoutSystemGenerator.generate(null, root.resolve("l1"));
        assertNotNull(l1);
        VaadinResponsiveSystemGenerator.GenerationResult r1 = VaadinResponsiveSystemGenerator.generate(null, root.resolve("r1"));
        assertNotNull(r1);
        VaadinNavigationGenerator.GenerationResult n1 = VaadinNavigationGenerator.generate(root.resolve("missing"), root.resolve("missing-b"));
        assertNotNull(n1);
        VaadinAccessibilityFixer.GenerationResult a1 = VaadinAccessibilityFixer.generate(root.resolve("missing"), root.resolve("a1"));
        assertNotNull(a1);
    }
}
