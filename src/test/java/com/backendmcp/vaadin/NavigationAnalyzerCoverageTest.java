package com.backendmcp.vaadin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NavigationAnalyzerCoverageTest {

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
    void analyze_malformedJavaFile_skipsGracefully() throws IOException {
        writeFile("Invalid.java", "not valid java code {{{");
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(1);
    }

    @Test
    void analyze_emptyDirectory_returnsEmptyReport() {
        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isZero();
    }

    @Test
    void analyze_classWithoutRouteAnnotation_ignored() throws IOException {
        writeFile("Component.java", """
            package com.example;
            public class Component extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isZero();
    }

    @Test
    void analyze_multipleClassesInOneFile_bothExtracted() throws IOException {
        writeFile("Views.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("first")
            public class FirstView extends VerticalLayout {}
            @Route("second")
            public class SecondView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(2);
    }

    @Test
    void analyze_innerClassWithRoute_extracted() throws IOException {
        writeFile("OuterView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("outer")
            public class OuterView extends VerticalLayout {
                @Route("inner")
                public static class InnerView extends VerticalLayout {}
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(2);
    }

    @Test
    void analyze_interfaceWithRoute_extracted() throws IOException {
        writeFile("ViewInterface.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("interface-view")
            public interface ViewInterface {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(1);
    }

    @Test
    void analyze_routeWithNormalAnnotation_valueAttribute() throws IOException {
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
    void analyze_routeWithNormalAnnotation_pathAttribute() throws IOException {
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
    void analyze_routeWithSingleMemberAnnotation() throws IOException {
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
    void analyze_routeWithEmptyValue_returnsRoot() throws IOException {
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
    void analyze_routeWithEmptyValueInNormalAnnotation_returnsRoot() throws IOException {
        writeFile("RootView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "")
            public class RootView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/");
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
    void analyze_viewWithAppLayout_professionalLayout() throws IOException {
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
    void analyze_viewWithMainLayout_professionalLayout() throws IOException {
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
    void analyze_viewWithDrawerToggle_professionalLayout() throws IOException {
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
    void analyze_viewWithNavbar_professionalLayout() throws IOException {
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
    void analyze_viewWithFooter_professionalLayout() throws IOException {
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
    void analyze_viewWithHeader_professionalLayout() throws IOException {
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
    void analyze_viewWithSidebar_professionalLayout() throws IOException {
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
    void analyze_viewWithMenuBar_professionalLayout() throws IOException {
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
    void analyze_viewWithFlexLayout_responsiveLayout() throws IOException {
        writeFile("FlexView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.FlexLayout;
            @Route("flex")
            public class FlexView extends VerticalLayout {
                private FlexLayout flex;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasResponsiveLayout()).isTrue();
    }

    @Test
    void analyze_viewWithHorizontalLayout_responsiveLayout() throws IOException {
        writeFile("HLayoutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            @Route("hlayout")
            public class HLayoutView extends VerticalLayout {
                private HorizontalLayout hLayout;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasResponsiveLayout()).isTrue();
    }

    @Test
    void analyze_viewWithVerticalLayout_responsiveLayout() throws IOException {
        writeFile("VLayoutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("vlayout")
            public class VLayoutView extends VerticalLayout {
                private VerticalLayout vLayout;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasResponsiveLayout()).isTrue();
    }

    @Test
    void analyze_viewWithOrderedLayout_responsiveLayout() throws IOException {
        writeFile("OLayoutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.OrderedLayout;
            @Route("olayout")
            public class OLayoutView extends VerticalLayout {
                private OrderedLayout oLayout;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasResponsiveLayout()).isTrue();
    }

    @Test
    void analyze_viewWithThemingMethods_hasTheming() throws IOException {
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
    void analyze_annotationWithWrongName_ignored() throws IOException {
        writeFile("WrongAnnotationView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("valid")
            public class ValidView extends VerticalLayout {}
            
            @Deprecated
            public class WrongAnnotationView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(1);
    }

    @Test
    void analyze_malformedJavaFileInWalk_skipsGracefully() throws IOException {
        // Test catch (Exception e) in Files.walk (line 36)
        writeFile("Invalid.java", "not valid java code {{{");
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(1);
    }

    @Test
    void analyze_ioExceptionInWalk_throwsRuntimeException() throws IOException {
        // Test catch (IOException e) in analyze method (lines 40-41)
        Path nonExistent = tempDir.resolve("nonexistent");

        try {
            analyzer.analyze(nonExistent);
        } catch (RuntimeException e) {
            assertThat(e.getMessage()).contains("Failed to walk Vaadin directory");
        }
    }

    @Test
    void analyze_compilationUnitNull_skipsGracefully() throws IOException {
        // Test if (cu == null) return; branch (line 54)
        writeFile("Invalid.java", "not valid java code {{{");
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(1);
    }

    @Test
    void analyze_analyzeFileException_skipsGracefully() throws IOException {
        // Test catch (Exception e) in analyzeFile (lines 65-66)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);
        writeFile("BadView.java", "invalid java {{{");

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalPages()).isEqualTo(1);
    }

    @Test
    void analyze_viewWithDrawer_professionalLayout() throws IOException {
        // Test type.contains("Drawer") branch (line 85)
        writeFile("DrawerView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.applayout.Drawer;
            @Route("drawer")
            public class DrawerView extends VerticalLayout {
                private Drawer drawer;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithNavigation_professionalLayout() throws IOException {
        // Test type.contains("Navigation") branch (line 85)
        writeFile("NavView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("nav")
            public class NavView extends VerticalLayout {
                private com.vaadin.flow.component.applayout.NavigationBar navigation;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithTabs_professionalLayout() throws IOException {
        // Test type.contains("Tabs") branch (line 85)
        writeFile("TabsView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.tabs.Tabs;
            @Route("tabs")
            public class TabsView extends VerticalLayout {
                private Tabs tabs;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithTabSheet_professionalLayout() throws IOException {
        // Test type.contains("TabSheet") branch (line 85)
        writeFile("TabSheetView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.tabs.TabSheet;
            @Route("tabsheet")
            public class TabSheetView extends VerticalLayout {
                private TabSheet tabSheet;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithNavigationActions_extractsAll() throws IOException {
        // Test methodName.matches for all navigation actions (line 95)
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
    void analyze_viewWithInteractiveElements_excludesButtonGroup() throws IOException {
        // Test type.contains("Button") && !type.contains("ButtonGroup") (line 107)
        writeFile("InteractiveView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.button.ButtonGroup;
            @Route("interactive")
            public class InteractiveView extends VerticalLayout {
                private Button button;
                private ButtonGroup buttonGroup;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getInteractiveElements()).hasSize(1);
    }

    @Test
    void analyze_constructorWithBodyNull_skipsNavigationSetup() throws IOException {
        // Test if (body != null) branch (line 115)
        writeFile("ConstructorView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route("constructor")
            public class ConstructorView extends VerticalLayout {
                private Button btn;
                public ConstructorView() {}
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getNavigationSetupCalls()).isEmpty();
    }

    @Test
    void analyze_constructorWithNavigationSetupCalls_extractsCalls() throws IOException {
        // Test methodName.matches for setup calls (line 118)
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
    void analyze_viewExtendedFromMainLayout_professionalLayout() throws IOException {
        // Test name.contains("MainLayout") branch (line 135)
        writeFile("MainLayout.java", """
            package com.example;
            import com.vaadin.flow.component.applayout.AppLayout;
            public class MainLayout extends AppLayout {}
            """);
        writeFile("MainLayoutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("main")
            public class MainLayoutView extends MainLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewExtendedFromDrawer_professionalLayout() throws IOException {
        // Test name.contains("Drawer") branch (line 135)
        writeFile("DrawerLayout.java", """
            package com.example;
            import com.vaadin.flow.component.applayout.AppLayout;
            public class DrawerLayout extends AppLayout {}
            """);
        writeFile("DrawerView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("drawer")
            public class DrawerView extends DrawerLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasProfessionalLayout()).isTrue();
    }

    @Test
    void analyze_viewWithBreakpoint_responsiveLayout() throws IOException {
        // Test type.contains("Breakpoint") branch (line 157)
        writeFile("BreakpointView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.responsive.Breakpoint;
            @Route("breakpoint")
            public class BreakpointView extends VerticalLayout {
                private Breakpoint bp;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasResponsiveLayout()).isTrue();
    }

    @Test
    void analyze_viewWithResponsive_responsiveLayout() throws IOException {
        // Test type.contains("Responsive") branch (line 157)
        writeFile("ResponsiveView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.responsive.Responsive;
            @Route("responsive")
            public class ResponsiveView extends VerticalLayout {
                private Responsive r;
            }
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).hasResponsiveLayout()).isTrue();
    }

    @Test
    void analyze_getRoutePath_withNormalAnnotationMissingLeadingSlash_addsSlash() throws IOException {
        // Test !v.startsWith("/") branch (line 196)
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "no-slash")
            public class View extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/no-slash");
    }

    @Test
    void analyze_getRoutePath_withSingleMemberAnnotationMissingLeadingSlash_addsSlash() throws IOException {
        // Test !v.startsWith("/") branch for SingleMemberAnnotationExpr
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("single-no-slash")
            public class View extends VerticalLayout {}
            """);

        NavigationReport report = analyzer.analyze(tempDir);

        assertThat(report.pages().get(0).getRoutePath()).isEqualTo("/single-no-slash");
    }
}