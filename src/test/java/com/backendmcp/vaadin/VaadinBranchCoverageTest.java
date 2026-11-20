package com.backendmcp.vaadin;

import com.backendmcp.vaadin.generator.VaadinAccessibilityFixer;
import com.backendmcp.vaadin.generator.VaadinComponentGenerator;
import com.backendmcp.vaadin.generator.VaadinLayoutSystemGenerator;
import com.backendmcp.vaadin.generator.VaadinNavigationGenerator;
import com.backendmcp.vaadin.generator.VaadinResponsiveSystemGenerator;
import com.backendmcp.vaadin.generator.VaadinThemeGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageTest {

    @TempDir
    Path root;

    private void view(String pkg, String name, String src) throws Exception {
        Path dir = root.resolve(pkg.replace('.', '/'));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(name + ".java"), "package " + pkg + ";\n" + src);
    }

    @Test
    void analyzers_coverRouteVariantsAndIssueBranches() throws Exception {
        view("a", "RootView", """
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.component.tabs.Tabs;
                import com.vaadin.flow.component.textfield.TextField;
                import com.vaadin.flow.router.Route;
                @Route
                public class RootView extends VerticalLayout {
                    private Button btn = new Button();
                    private Icon ico = new Icon();
                    public RootView() {
                        setWidth("100px");
                        setHeight("50px");
                        getStyle().set("color", "#ff0000");
                        getStyle().set("background-color", "#00ff00");
                        getStyle().set("padding", "12px");
                        getStyle().set("margin", "8px");
                        getStyle().set("border-radius", "4px");
                        add(new TextField("Name"));
                        add(ico);
                        VerticalLayout inner = new VerticalLayout();
                        inner.setWidth("300px");
                        inner.add(new Icon());
                        add(inner);
                        HorizontalLayout hl = new HorizontalLayout();
                        hl.setHeight("40px");
                        add(hl);
                        Tabs tabs = new Tabs();
                        add(tabs);
                        btn.addClickListener(e -> {});
                        btn.setTabIndex(2);
                        addClassName("error");
                    }
                }
                """);
        view("a", "ValuedView", """
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route("valued")
                public class ValuedView extends VerticalLayout {
                    public ValuedView() { setWidth("200px"); }
                }
                """);
        view("a", "EmptyView", """
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route("")
                public class EmptyView extends VerticalLayout { }
                """);
        view("a", "PathView", """
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route(value = "path")
                public class PathView extends VerticalLayout { }
                """);
        view("a", "Plain", "public class Plain { public void m(){} }");

        VaadinStyleReport style = new VaadinStyleAnalyzer().analyze(root);
        assertNotNull(style);
        assertFalse(style.issues().isEmpty());

        VaadinAccessibilityReport a11y = new VaadinAccessibilityAnalyzer().analyze(root);
        assertNotNull(a11y);
        assertFalse(a11y.issues().isEmpty());

        VaadinLayoutReport layout = new VaadinLayoutAnalyzer().analyze(root);
        assertNotNull(layout);
        assertFalse(layout.issues().isEmpty());

        VaadinLayoutFixResult fixes = new VaadinLayoutFixer().fix(root);
        assertNotNull(fixes);
        assertFalse(fixes.fixes().isEmpty());

        NavigationReport nav = new NavigationAnalyzer().analyze(root);
        assertNotNull(nav);
        assertFalse(nav.pages().isEmpty());

        UserFlowReport flow = new UserFlowAnalyzer().analyze(root);
        assertNotNull(flow);
        assertNotNull(flow.getNodes());
    }

    @Test
    void generators_executeAdditionalPaths() throws Exception {
        Path vaadinRoot = root.resolve("v");
        Path backendRoot = root.resolve("b");
        Path out = root.resolve("out");
        Files.createDirectories(vaadinRoot);
        Files.createDirectories(backendRoot);
        Files.createDirectories(out);

        // Routed view for navigation/accessibility/component contexts
        Path vdir = vaadinRoot.resolve("com/example");
        Files.createDirectories(vdir);
        Files.writeString(vdir.resolve("HomeView.java"), """
                package com.example;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.grid.Grid;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.data.binder.Binder;
                import com.vaadin.flow.router.Route;
                @Route("")
                public class HomeView extends VerticalLayout {
                    private Button save = new Button();
                    private Binder<PersonDto> binder = new Binder<>(PersonDto.class);
                    private Grid<PersonDto> grid = new Grid<>(PersonDto.class);
                    public HomeView() { Icon i = new Icon(); add(i); }
                }
                """);
        Files.writeString(vdir.resolve("OtherView.java"), """
                package com.example;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route("other")
                public class OtherView extends VerticalLayout { }
                """);
        Files.writeString(vdir.resolve("PersonDto.java"), """
                package com.example;
                public class PersonDto { private String name; public String getName(){return name;} public void setName(String n){this.name=n;} }
                """);

        Path bdir = backendRoot.resolve("com/example");
        Files.createDirectories(bdir);
        Files.writeString(bdir.resolve("PersonDto.java"), """
                package com.example;
                public class PersonDto { private String name; private String email; public String getName(){return name;} public String getEmail(){return email;} public void setName(String n){this.name=n;} public void setEmail(String e){this.email=e;} }
                """);
        Files.writeString(bdir.resolve("Person.java"), """
                package com.example;
                import jakarta.persistence.*;
                @Entity public class Person { @Id private Long id; private String name; public String getName(){return name;} }
                """);
        Files.writeString(bdir.resolve("PersonController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController @RequestMapping("/api/persons")
                public class PersonController { @GetMapping public String list(){return "";} @PostMapping public String create(){return "";} }
                """);

        VaadinThemeGenerator.GenerationResult theme = VaadinThemeGenerator.generate(vaadinRoot, out.resolve("theme"));
        assertNotNull(theme);
        VaadinLayoutSystemGenerator.GenerationResult layout = VaadinLayoutSystemGenerator.generate(vaadinRoot, out.resolve("layout"));
        assertNotNull(layout);
        VaadinResponsiveSystemGenerator.GenerationResult resp = VaadinResponsiveSystemGenerator.generate(vaadinRoot, out.resolve("resp"));
        assertNotNull(resp);
        VaadinNavigationGenerator.GenerationResult nav = VaadinNavigationGenerator.generate(vaadinRoot, backendRoot);
        assertNotNull(nav);
        VaadinAccessibilityFixer.GenerationResult a11y = VaadinAccessibilityFixer.generate(vaadinRoot, out.resolve("a11y"));
        assertNotNull(a11y);
        VaadinComponentGenerator.GenerationResult comp = VaadinComponentGenerator.generate(vaadinRoot, backendRoot, out.resolve("comp"));
        assertNotNull(comp);
    }
}
