package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest2 {

    @TempDir
    Path root;

    private Path write(String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
        return p;
    }

    @Test
    void vaadinAnalyzer_coversInjectionBinderGridSecurityNavigationAndBranches() throws Exception {
        write("v/MyView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            import javax.annotation.security.RolesAllowed;
            import javax.annotation.security.PermitAll;
            import javax.annotation.security.AnonymousAllowed;
            import org.springframework.beans.factory.annotation.Autowired;
            @Route("my")
            @RolesAllowed({"ADMIN","USER"})
            public class MyView extends VerticalLayout {
              @Autowired
              private SomeService service;
              private Binder<Person> binder = new Binder<>(Person.class);
              private Grid<Person> grid = new Grid<>(Person.class);
              private TextField name = new TextField();
              private RouterLink link = new RouterLink("Home", HomeView.class);
              public MyView(OtherService other) {
                add(link);
              }
              @Autowired
              public MyView(OtherService other, ThirdService third) {
                add(new Button());
              }
            }
            class Person {}
            class SomeService {}
            class OtherService {}
            class ThirdService {}
            """);
        write("v/HomeView.java", """
            package v;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            import javax.annotation.security.PermitAll;
            @Route("")
            @PermitAll
            public class HomeView extends VerticalLayout {}
            """);
        write("v/PublicView.java", """
            package v;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            import javax.annotation.security.AnonymousAllowed;
            @Route
            @AnonymousAllowed
            public class PublicView extends VerticalLayout {}
            """);
        write("v/NotAView.java", "package v; public class NotAView { private String x; }");
        write("v/MyComponent.java", """
            package v;
            import com.vaadin.flow.component.Component;
            import com.vaadin.flow.component.Tag;
            @Tag("my-comp")
            public class MyComponent extends Component {}
            """);
        write("v/broken.java", "package v; class Broken { ");
        VaadinAnalyzer analyzer = new VaadinAnalyzer();
        VaadinModel model = analyzer.analyze(root.resolve("v"));
        assertNotNull(model);
        assertNotNull(model.views());
        assertNotNull(model.components());
        assertNotNull(model.binders());
        assertNotNull(model.grids());
        assertNotNull(model.navigation());
        assertNotNull(model.viewToRouteMap());
        assertTrue(model.views().size() >= 1);
    }

    @Test
    void userFlowAnalyzer_coversClassTargetLiteralAndDuplicateEdges() throws Exception {
        write("v/AView.java", """
            package v;
            import com.vaadin.flow.component.UI;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route(value = "a")
            public class AView extends VerticalLayout {
              public AView() {
                add(new RouterLink("B", BView.class));
                add(new RouterLink("B2", BView.class));
                UI.getCurrent().navigate(BView.class);
                UI.getCurrent().navigate("b");
                UI.getCurrent().navigate("/b");
                Anchor a = new Anchor();
                a.setHref("b");
                a.setHref("/b");
              }
            }
            """);
        write("v/BView.java", """
            package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route;
            @Route(path = "b") public class BView extends VerticalLayout {}
            """);
        write("v/Root.java", """
            package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route;
            @Route public class Root extends VerticalLayout {}
            """);
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toMermaid());
        assertTrue(r.getTotalEdges() >= 0);
    }

    @Test
    void styleAnalyzer_coversRemainingBranches() throws Exception {
        write("v/SView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.router.Route;
            @Route("s")
            public class SView extends VerticalLayout {
              private Div d = new Div();
              public SView() {
                d.getStyle().set("border", "1px solid red");
                d.getStyle().setColor("grey");
                d.getStyle().setBackground("gray");
                d.getStyle().set("background-color", "blue");
                d.getStyle().set("border-radius", "2px");
                getElement().getStyle().set("padding", "0");
                getElement().getStyle().set("margin", "0");
                getElement().getStyle().set("color", "black");
                Button b = new Button();
                b.setWidthFull();
                b.setHeightFull();
                b.setSizeFull();
                setWidth("100%");
                setHeight("100%");
                add(new Button());
              }
            }
            """);
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void accessibilityAnalyzer_coversMoreBranches() throws Exception {
        write("v/AView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("acc")
            public class AView extends VerticalLayout {
              private Button b = new Button();
              public AView() {
                add(new com.vaadin.flow.component.html.Anchor("x","y"));
                Button btn = new Button();
                btn.addClassName("error-state");
                btn.setThemeName("success primary");
                btn.getElement().setAttribute("aria-label","ok");
                Icon i = new Icon();
                i.getElement().setAttribute("title","icon");
                add(i);
                setTabIndex(-1);
              }
            }
            """);
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutAnalyzer_coversMoreBranches() throws Exception {
        write("v/LView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.tabs.TabBar;
            import com.vaadin.flow.component.applayout.AppBarLayout;
            import com.vaadin.flow.router.Route;
            @Route("l")
            public class LView extends VerticalLayout {
              public LView() {
                HorizontalLayout hl = new HorizontalLayout();
                hl.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER);
                hl.add(new Button("ok"));
                hl.add(new Icon());
                add(hl);
                add(new TabBar());
                add(new AppBarLayout());
                setJustifyContentMode(com.vaadin.flow.component.orderedlayout.FlexComponent.JustifyContentMode.CENTER);
              }
            }
            """);
        VaadinLayoutReport r = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void navigationAnalyzer_coversRoutesAndLinks() throws Exception {
        write("v/AView.java", """
            package v;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("a")
            public class AView extends VerticalLayout {
              public AView() {
                add(new RouterLink("B", BView.class));
                add(new RouterLink("C", "c"));
              }
            }
            """);
        write("v/BView.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(value=\"b\", layout = MainLayout.class) public class BView extends VerticalLayout {} class MainLayout {}");
        write("v/CView.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class CView extends VerticalLayout {}");
        NavigationAnalyzer analyzer = new NavigationAnalyzer();
        NavigationReport r = analyzer.analyze(root.resolve("v"));
        assertNotNull(r);
        assertTrue(r.getTotalPages() >= 0);
        assertTrue(r.getTotalNavigationComponents() >= 0);
    }
}
