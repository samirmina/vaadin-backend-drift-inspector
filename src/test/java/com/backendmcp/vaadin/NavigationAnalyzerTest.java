package com.backendmcp.vaadin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

class NavigationAnalyzerTest {

    private NavigationAnalyzer analyzer;

    @BeforeEach
    void setUp() {
        analyzer = new NavigationAnalyzer();
    }

    @TempDir
    Path tempDir;

    private Path writeFile(String name, String content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.writeString(file, content);
        return file;
    }

    @Test
    void analyze_emptyDirectory_returnsEmptyReport() {
        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isZero();
    }

    @Test
    void analyze_singleRouteView_returnsPageWithRoute() throws IOException {
        writeFile("MyView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("my-view")
            public class MyView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(1);
        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/my-view");
        assertThat(report.pages().get(0).getViewClass()).isEqualTo("com.example.MyView");
    }

    @Test
    void analyze_routeWithEmptyValue_returnsRootPath() throws IOException {
        writeFile("RootView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class RootView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/");
    }

    @Test
    void analyze_routeWithSingleMemberAnnotation_returnsPath() throws IOException {
        writeFile("SingleView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("single")
            public class SingleView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/single");
    }

    @Test
    void analyze_routeWithNormalAnnotationValue_returnsPath() throws IOException {
        writeFile("NormalView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "normal")
            public class NormalView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/normal");
    }

    @Test
    void analyze_routeWithPathAttribute_returnsPath() throws IOException {
        writeFile("PathView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(path = "path-view")
            public class PathView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/path-view");
    }

    @Test
    void analyze_routeWithLayoutAttribute_extractsLayout() throws IOException {
        writeFile("LayoutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "layout", layout = MainLayout.class)
            public class LayoutView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/layout");
    }

    @Test
    void analyze_viewWithAppLayout_extractsProfessionalLayout() throws IOException {
        writeFile("AppLayoutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.AppLayout;
            @Route("app")
            public class AppLayoutView extends AppLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithMainLayout_extractsProfessionalLayout() throws IOException {
        writeFile("MainLayoutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.AppLayout;
            public class MainLayout extends AppLayout {}
            @Route("main")
            public class MainLayoutView extends MainLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithDrawer_extractsProfessionalLayout() throws IOException {
        writeFile("DrawerView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.DrawerToggle;
            @Route("drawer")
            public class DrawerView extends VerticalLayout {
                private DrawerToggle drawerToggle;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithNavbarField_extractsProfessionalLayout() throws IOException {
        writeFile("NavbarView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.Navbar;
            @Route("navbar")
            public class NavbarView extends VerticalLayout {
                private Navbar navbar;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithFooterField_extractsProfessionalLayout() throws IOException {
        writeFile("FooterView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.Footer;
            @Route("footer")
            public class FooterView extends VerticalLayout {
                private Footer footer;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithHeaderField_extractsProfessionalLayout() throws IOException {
        writeFile("HeaderView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.Header;
            @Route("header")
            public class HeaderView extends VerticalLayout {
                private Header header;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithSidebarField_extractsProfessionalLayout() throws IOException {
        writeFile("SidebarView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.Sidebar;
            @Route("sidebar")
            public class SidebarView extends VerticalLayout {
                private Sidebar sidebar;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithMenuBarField_extractsProfessionalLayout() throws IOException {
        writeFile("MenuBarView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.menubar.MenuBar;
            @Route("menubar")
            public class MenuBarView extends VerticalLayout {
                private MenuBar menuBar;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithResponsiveLayoutComponents_setsResponsiveLayout() throws IOException {
        writeFile("ResponsiveView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.FlexLayout;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.orderedlayout.OrderedLayout;
            @Route("responsive")
            public class ResponsiveView extends VerticalLayout {
                private FlexLayout flex;
                private HorizontalLayout hLayout;
                private VerticalLayout vLayout;
                private OrderedLayout oLayout;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasResponsiveLayout()).isTrue();
    }

    @Test
    void analyze_viewWithBreakpointComponent_setsResponsiveLayout() throws IOException {
        writeFile("BreakpointView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.FlexLayout;
            @Route("breakpoint")
            public class BreakpointView extends VerticalLayout {
                private FlexLayout breakpoint;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasResponsiveLayout()).isTrue();
    }

    @Test
    void analyze_viewWithThemingMethods_setsHasTheming() throws IOException {
        writeFile("ThemedView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("themed")
            public class ThemedView extends VerticalLayout {
                public void addTheme() {}
                public void addCss() {}
                public void setTheme() {}
                public void addStyle() {}
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasTheming()).isTrue();
    }

    @Test
    void analyze_viewWithNavigationComponents_extractsComponents() throws IOException {
        writeFile("NavCompView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.component.applayout.Drawer;
            import com.vaadin.flow.component.tabs.Tabs;
            import com.vaadin.flow.component.tabs.TabSheet;
            import com.vaadin.flow.component.menubar.MenuBar;
            @Route("navcomp")
            public class NavCompView extends VerticalLayout {
                private AppLayout appLayout;
                private Drawer drawer;
                private Tabs tabs;
                private TabSheet tabSheet;
                private MenuBar menuBar;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getNavigationComponents()).hasSize(5);
    }

    @Test
    void analyze_viewWithNavigationActions_extractsActions() throws IOException {
        writeFile("NavActionView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route("navaction")
            public class NavActionView extends VerticalLayout {
                private Button btn;
                public void init() {
                    add(btn);
                    addComponent(btn);
                    addToNavbar(btn);
                    addToDrawer(btn);
                    setNavigationTarget(btn, "target");
                }
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getNavigationActions()).hasSize(5);
    }

    @Test
    void analyze_viewWithInteractiveElements_extractsElements() throws IOException {
        writeFile("InteractiveView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.router.RouterLink;
            import com.vaadin.flow.component.button.Button;
            @Route("interactive")
            public class InteractiveView extends VerticalLayout {
                private Anchor anchor;
                private RouterLink routerLink;
                private Button button;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getInteractiveElements()).hasSize(3);
    }

    @Test
    void analyze_viewWithButtonGroup_excludesFromInteractive() throws IOException {
        writeFile("ButtonGroupView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.ButtonGroup;
            @Route("buttongroup")
            public class ButtonGroupView extends VerticalLayout {
                private ButtonGroup buttonGroup;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getInteractiveElements()).isEmpty();
    }

    @Test
    void analyze_viewWithConstructorNavigationSetup_extractsCalls() throws IOException {
        writeFile("ConstructorNavView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route("constructor")
            public class ConstructorNavView extends VerticalLayout {
                private Button btn;
                public ConstructorNavView() {
                    addToNavbar(btn);
                    addToDrawer(btn);
                    setDrawerOpened(true);
                    setNavigationTarget(btn, "target");
                    addToMenu(btn);
                }
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getNavigationSetupCalls()).hasSize(5);
    }

    @Test
    void analyze_multipleViews_returnsAllPages() throws IOException {
        writeFile("View1.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("view1")
            public class View1 extends VerticalLayout {}
            """);
        writeFile("View2.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("view2")
            public class View2 extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(2);
    }

    @Test
    void analyze_nonRouteClass_ignoresClass() throws IOException {
        writeFile("NonRoute.java", """
            package com.example;
            public class NonRoute extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isZero();
    }

    @Test
    void analyze_invalidJavaFile_skipsGracefully() throws IOException {
        writeFile("Invalid.java", "not valid java");
        writeFile("ValidView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("valid")
            public class ValidView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(1);
    }

    @Test
    void analyze_subDirectory_findsViews() throws IOException {
        Path subDir = tempDir.resolve("sub");
        Files.createDirectories(subDir);
        Files.writeString(subDir.resolve("SubView.java"), """
            package com.example.sub;
            import com.vaadin.flow.router.Route;
            @Route("sub")
            public class SubView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(1);
        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/sub");
    }

    @Test
    void analyze_routeWithSingleMemberAnnotationEmptyValue_returnsRoot() throws IOException {
        writeFile("EmptySingleView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class EmptySingleView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/");
    }

    @Test
    void analyze_routeWithSingleMemberAnnotationMissingLeadingSlash_addsSlash() throws IOException {
        writeFile("NoSlashSingleView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("no-slash")
            public class NoSlashSingleView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/no-slash");
    }

    @Test
    void analyze_routeWithPlainAnnotation_returnsRoot() throws IOException {
        writeFile("PlainRouteView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route
            public class PlainRouteView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/");
    }

    @Test
    void analyze_routeWithNormalAnnotationEmptyValue_returnsRoot() throws IOException {
        writeFile("NormalEmptyView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "")
            public class NormalEmptyView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/");
    }

    @Test
    void analyze_routeWithNormalAnnotationMissingLeadingSlash_addsSlash() throws IOException {
        writeFile("NormalNoSlashView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "no-slash")
            public class NormalNoSlashView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/no-slash");
    }

    @Test
    void analyze_routeWithPathAttribute_returnsPath2() throws IOException {
        writeFile("PathAttrView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(path = "path-attr")
            public class PathAttrView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/path-attr");
    }

    @Test
    void analyze_pageWithNavigationActionsInMethod_extractsActions() throws IOException {
        writeFile("NavActionInMethodView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route("nav-action-method")
            public class NavActionInMethodView extends VerticalLayout {
                private Button btn;
                public void setup() {
                    add(btn);
                    addComponent(btn);
                    addToNavbar(btn);
                    addToDrawer(btn);
                    setNavigationTarget(btn, "target");
                }
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getNavigationActions()).hasSize(5);
    }

    @Test
    void analyze_pageWithLayoutComponents_extractsProfessionalLayout() throws IOException {
        writeFile("LayoutComponentsView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.Navbar;
            import com.vaadin.flow.component.applayout.Footer;
            import com.vaadin.flow.component.applayout.Header;
            import com.vaadin.flow.component.applayout.Sidebar;
            import com.vaadin.flow.component.menubar.MenuBar;
            @Route("layout-components")
            public class LayoutComponentsView extends VerticalLayout {
                private Navbar navbar;
                private Footer footer;
                private Header header;
                private Sidebar sidebar;
                private MenuBar menuBar;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
        assertThat(report.pages().get(0).getLayoutComponents()).hasSize(5);
    }

    @Test
    void analyze_pageWithResponsiveComponents_setsResponsiveLayout() throws IOException {
        writeFile("ResponsiveComponentsView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.FlexLayout;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.orderedlayout.OrderedLayout;
            import com.vaadin.flow.component.orderedlayout.Breakpoint;
            @Route("responsive-components")
            public class ResponsiveComponentsView extends VerticalLayout {
                private FlexLayout flex;
                private HorizontalLayout hLayout;
                private VerticalLayout vLayout;
                private OrderedLayout oLayout;
                private Breakpoint breakpoint;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasResponsiveLayout()).isTrue();
    }

    @Test
    void analyze_pageWithThemingMethods_setsHasTheming() throws IOException {
        writeFile("ThemingMethodsView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("theming-methods")
            public class ThemingMethodsView extends VerticalLayout {
                public void addTheme() {}
                public void addCss() {}
                public void setTheme() {}
                public void addStyle() {}
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasTheming()).isTrue();
    }

    @Test
    void analyze_pageWithDrawerToggle_extractsProfessionalLayout() throws IOException {
        writeFile("DrawerToggleView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.DrawerToggle;
            @Route("drawer-toggle")
            public class DrawerToggleView extends VerticalLayout {
                private DrawerToggle drawerToggle;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
        assertThat(report.pages().get(0).getLayoutComponents()).hasSize(1);
    }

    @Test
    void analyze_pageWithNavigationComponentsAllTypes_extractsAll() throws IOException {
        writeFile("AllNavCompView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.component.applayout.Drawer;
            import com.vaadin.flow.component.tabs.Tabs;
            import com.vaadin.flow.component.tabs.TabSheet;
            import com.vaadin.flow.component.menubar.MenuBar;
            @Route("all-nav-comp")
            public class AllNavCompView extends VerticalLayout {
                private AppLayout appLayout;
                private Drawer drawer;
                private Tabs tabs;
                private TabSheet tabSheet;
                private MenuBar menuBar;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getNavigationComponents()).hasSize(5);
    }

    @Test
    void analyze_analyzeIOExceptionIsHandled() throws ReflectiveOperationException {
        var method = NavigationAnalyzer.class.getDeclaredMethod("handleAnalyzeIOException", IOException.class);
        method.setAccessible(true);
        NavigationAnalyzer analyzer = new NavigationAnalyzer();
        try {
            method.invoke(analyzer, new IOException("test"));
            fail("Expected RuntimeException to be thrown");
        } catch (InvocationTargetException e) {
            assertThat(e.getCause()).isInstanceOf(RuntimeException.class);
            assertThat(e.getCause().getMessage()).isEqualTo("Failed to walk Vaadin directory");
        }
    }

    @Test
    void analyze_analyzeFileExceptionIsHandled() throws IOException {
        writeFile("Invalid.java", "not valid java");
        writeFile("ValidView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("valid")
            public class ValidView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(1);
    }
}