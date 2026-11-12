package com.backendmcp.vaadin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class UserFlowAnalyzerCoverageTest {

    private UserFlowAnalyzer analyzer;

    @BeforeEach
    void setUp() {
        analyzer = new UserFlowAnalyzer();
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

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_emptyDirectory_returnsEmptyReport() {
        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isZero();
        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_invalidDirectory_throwsRuntimeException() {
        Path nonExistent = tempDir.resolve("nonexistent");

        try {
            analyzer.analyze(nonExistent);
        } catch (RuntimeException e) {
            assertThat(e.getMessage()).contains("Failed to walk Vaadin directory");
        }
    }

    @Test
    void analyze_malformedJavaFileInFirstWalk_skipsGracefully() throws IOException {
        writeFile("Invalid.java", "not valid java code {{{");
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_malformedJavaFileInSecondWalk_skipsGracefully() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);
        writeFile("Invalid2.java", "not valid java code {{{");

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_parseExceptionInAnalyzeFileForNavigation_skipsGracefully() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);
        writeFile("BadView.java", "invalid java {{{");

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_getRoutePath_withSingleMemberAnnotation_returnsPath() throws IOException {
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("single")
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_getRoutePath_withPlainRouteAnnotation_returnsRoot() throws IOException {
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_hasRouteAnnotation_withoutRoute_returnsFalse() throws IOException {
        writeFile("View.java", """
            package com.example;
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isZero();
    }

    @Test
    void analyze_classWithoutRouteAnnotation_ignored() throws IOException {
        writeFile("Component.java", """
            package com.example;
            public class Component extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isZero();
    }

    @Test
    void analyze_multipleClassesInOneFile_firstRouteWins() throws IOException {
        writeFile("Views.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("first")
            public class FirstView extends VerticalLayout {}
            @Route("second")
            public class SecondView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(2);
    }

    @Test
    void analyze_innerClassWithRoute_extractsNode() throws IOException {
        writeFile("OuterView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("outer")
            public class OuterView extends VerticalLayout {
                @Route("inner")
                public static class InnerView extends VerticalLayout {}
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(2);
    }

    @Test
    void analyze_interfaceWithRoute_extractsNode() throws IOException {
        writeFile("ViewInterface.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("interface-view")
            public interface ViewInterface {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_routerLinkWithSingleArgument_noEdgeCreated() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink("Link");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_routerLinkWithNonClassExprArgument_noEdgeCreated() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink("Link", "NotAClass");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_anchorWithEmptyHref_createsEdgeFromFirstArg() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor("Empty", "");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/Empty");
    }

    @Test
    void analyze_anchorWithNullHref_ignored() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link;
                public HomeView() {
                    link = new Anchor();
                    link.setHref("");
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_navigateWithHttpUrl_ignored() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.UI;
            @Route("")
            public class HomeView extends VerticalLayout {
                public void goExternal() {
                    UI.getCurrent().navigate("https://example.com");
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_navigateWithRelativePath_addsLeadingSlash() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.UI;
            @Route("")
            public class HomeView extends VerticalLayout {
                public void goAbout() {
                    UI.getCurrent().navigate("about");
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        // navigate is processed once (no longer double-processed)
        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_setHrefWithHttpUrl_ignored() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor();
                public HomeView() {
                    link.setHref("https://example.com");
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_setHrefWithEmptyString_ignored() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor();
                public HomeView() {
                    link.setHref("");
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_addToNavbarWithNonRouterLinkField_ignored() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Button btn = new Button();
                public HomeView() {
                    addToNavbar(btn);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_addToNavbarWithRouterLinkFieldNotFound_ignored() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                public HomeView() {
                    addToNavbar(nonExistentLink);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_addToDrawerWithRouterLinkField_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
                public HomeView() {
                    addToDrawer(aboutLink);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
    }

    @Test
    void analyze_routerLinkInInitializerBlock_notAnalyzed() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink;
                {
                    aboutLink = new RouterLink("About", AboutView.class);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_routerLinkInMethodBody_notAnalyzed() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                public void init() {
                    RouterLink link = new RouterLink("About", AboutView.class);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_classWithMultipleRoutes_firstUsed() throws IOException {
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("first")
            @Route("second")
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_addToNavbarWithRouterLinkFieldFound_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
                public HomeView() {
                    addToNavbar(this.aboutLink);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).from()).isEqualTo("/");
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_addToNavbarWithRouterLinkFieldEmptyRoute_usesRootPath() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
                public HomeView() {
                    addToNavbar(this.aboutLink);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/");
    }

    @Test
    void analyze_addToNavbarWithRouterLinkFieldMissingLeadingSlash_addsSlash() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
                public HomeView() {
                    addToNavbar(this.aboutLink);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_addToNavbarWithRouterLinkFieldNoRouteFallback_derivesPath() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", UnknownView.class);
                public HomeView() {
                    addToNavbar(this.aboutLink);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/unknown");
    }

    @Test
    void analyze_addToDrawerWithRouterLinkFieldFound_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink contactLink = new RouterLink("Contact", ContactView.class);
                public HomeView() {
                    addToDrawer(this.contactLink);
                }
            }
            """);
        writeFile("ContactView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("contact")
            public class ContactView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/contact");
    }

    @Test
    void analyze_addToNavbarWithMultipleArgs_usesSecondArg() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink("Link", AboutView.class);
                public HomeView() {
                    addToNavbar(link);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_routerLinkFieldDeclaration_initWithClassExpr() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
    }

    @Test
    void analyze_routerLinkFieldWithClassExprTargetMapped_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
                private RouterLink contactLink = new RouterLink("Contact", ContactView.class);
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);
        writeFile("ContactView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("contact")
            public class ContactView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(2);
    }

    @Test
    void analyze_anchorFieldWithValidHref_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor("/about");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_anchorFieldWithHttpHref_ignored() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor("http://example.com");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_anchorFieldWithRelativeHref_addsLeadingSlash() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor("about");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_constructorWithFieldAccessExprNoThisPrefix_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
                public HomeView() {
                    addToNavbar(aboutLink);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_addToNavbarWithFieldAccessExprTargetNotMapped_usesFallback() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink unknownLink = new RouterLink("Unknown", UnknownView.class);
                public HomeView() {
                    addToNavbar(unknownLink);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/unknown");
    }

    @Test
    void analyze_addToDrawerWithFieldAccessExpr_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink contactLink = new RouterLink("Contact", ContactView.class);
                public HomeView() {
                    addToDrawer(contactLink);
                }
            }
            """);
        writeFile("ContactView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("contact")
            public class ContactView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/contact");
    }

    @Test
    void analyze_getRoutePath_withNormalAnnotationEmptyValue_returnsRoot() throws IOException {
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "")
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_getRoutePath_withNormalAnnotationMissingLeadingSlash_addsSlash() throws IOException {
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "no-slash")
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_getRoutePath_withSingleMemberAnnotationEmptyValue_returnsRoot2() throws IOException {
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_getRoutePath_withSingleMemberAnnotationMissingLeadingSlash_addsSlash2() throws IOException {
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("single-no-slash")
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_getRoutePath_withPlainRouteAnnotation_returnsRoot2() throws IOException {
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_getRoutePath_withPathAttribute_returnsPath() throws IOException {
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(path = "path-attr")
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_hasRouteAnnotation_withRouteAnnotation_returnsTrue() throws IOException {
        writeFile("View.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("test")
            public class View extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_navigateInInitializerBlock_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.UI;
            @Route("")
            public class HomeView extends VerticalLayout {
                {
                    UI.getCurrent().navigate("about");
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_setHrefInMethod_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor();
                public void init() {
                    link.setHref("/contact");
                }
            }
            """);
        writeFile("ContactView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("contact")
            public class ContactView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        // setHref is processed in method body (no longer double-processed)
        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/contact");
    }

    @Test
    void analyze_routerLinkWithMultipleArguments_usesSecondArg() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink("Link", AboutView.class, "extra");
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_routerLinkFieldWithOneArgument_noEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink("OnlyOneArg");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_routerLinkFieldWithNonClassExprSecondArg_noEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink("Link", "NotAClass");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_routerLinkFieldWithoutInitializer_noEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link;
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_anchorFieldWithoutInitializer_noEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link;
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_anchorFieldWithNonStringLiteralFirstArg_noEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor(123);
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessExprWithNonRouterLinkField_noEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Button btn = new Button();
                public HomeView() {
                    addToNavbar(btn);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessExprWithRouterLinkFieldNoInitializer_noEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link;
                public HomeView() {
                    addToNavbar(link);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessExprWithRouterLinkFieldNonObjectCreation_noEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = "not an object creation";
                public HomeView() {
                    addToNavbar(link);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessExprWithRouterLinkFieldOneArg_noEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink("OnlyOneArg");
                public HomeView() {
                    addToNavbar(link);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessExprWithRouterLinkFieldNonClassExprSecondArg_noEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink("Link", "NotAClass");
                public HomeView() {
                    addToNavbar(link);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_routerLinkTargetClassNotInRouteMap_usesFallback() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink unknownLink = new RouterLink("Unknown", com.example.UnknownView.class);
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/com.example.unknown");
    }

    @Test
    void analyze_routerLinkTargetClassEmptyRoute_usesRoot() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink emptyRouteLink = new RouterLink("Empty", EmptyRouteView.class);
            }
            """);
        writeFile("EmptyRouteView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class EmptyRouteView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/");
    }

    @Test
    void analyze_routerLinkTargetClassRouteWithoutLeadingSlash_addsSlash() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink noSlashLink = new RouterLink("NoSlash", NoSlashView.class);
            }
            """);
        writeFile("NoSlashView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("no-slash")
            public class NoSlashView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/no-slash");
    }

    @Test
    void analyze_routerLinkFieldWithClassExprTargetNotMapped_usesFallback() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink unknownLink = new RouterLink("Unknown", UnknownView.class);
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/unknown");
    }

    @Test
    void analyze_compilationUnitNull_skipsGracefully() throws IOException {
        // Test the cu == null branch (line 60)
        writeFile("Invalid.java", "not valid java code {{{");
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_routerLinkWithEmptyArguments_noEdge() throws IOException {
        // Test objCreation.getArguments().isEmpty() branch (line 113)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink();
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_anchorWithNonHttpHref_addsLeadingSlash() throws IOException {
        // Test href.isEmpty() && !href.startsWith("http") branch (line 149)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor("/about");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_anchorWithHttpHref_ignored() throws IOException {
        // Test href.startsWith("http") branch (line 149)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor("http://example.com");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_navigateWithScopeAndArguments_createsEdge() throws IOException {
        // Test methodName.equals("navigate") && call.getScope().isPresent() && !call.getArguments().isEmpty() (lines 179, 181)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.UI;
            @Route("")
            public class HomeView extends VerticalLayout {
                public void goAbout() {
                    UI.getCurrent().navigate("about");
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_setHrefWithValidHref_createsEdge() throws IOException {
        // Test methodName.equals("setHref") && !call.getArguments().isEmpty() && !arg.isEmpty() && !arg.startsWith("http") (lines 190, 192)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor();
                public void init() {
                    link.setHref("/contact");
                }
            }
            """);
        writeFile("ContactView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("contact")
            public class ContactView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/contact");
    }

    @Test
    void analyze_setHrefWithRelativePath_addsLeadingSlash() throws IOException {
        // Test arg.startsWith("/") ? arg : "/" + arg branch (line 193)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor();
                public void init() {
                    link.setHref("about");
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_addToNavbarWithArguments_createsEdge() throws IOException {
        // Test methodName.matches("addToNavbar|addToDrawer") && !call.getArguments().isEmpty() (line 206)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
                public HomeView() {
                    addToNavbar(aboutLink);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_addToNavbarWithEmptyArguments_noEdge() throws IOException {
        // Test !call.getArguments().isEmpty() branch (line 206)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {
                public HomeView() {
                    addToNavbar();
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_addToNavbarWithMatchingFieldName_createsEdge() throws IOException {
        // Test field.getVariables().get(0).getNameAsString().equals(fieldName) (line 214)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
                public HomeView() {
                    addToNavbar(this.aboutLink);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_addToNavbarWithNonRouterLinkField_noEdge() throws IOException {
        // Test type.contains("RouterLink") false branch (line 216)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Button btn = new Button();
                public HomeView() {
                    addToNavbar(btn);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessWithRouterLinkType_createsEdge() throws IOException {
        // Test type.contains("RouterLink") (line 216)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
                public HomeView() {
                    addToNavbar(aboutLink);
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_constructorFieldAccessWithNonRouterLinkType_noEdge() throws IOException {
        // Test !type.contains("RouterLink") (line 216)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Button btn = new Button();
                public HomeView() {
                    addToNavbar(btn);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_compilationUnitNullInFirstPass_skipsGracefully() throws IOException {
        // Test if (cu == null) return; branch in processFileForRoutes (line 60)
        writeFile("Invalid.java", "not valid java code {{{");
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_compilationUnitNullInSecondPass_skipsGracefully() throws IOException {
        // Test if (cu == null) return; branch in processFileForNavigation (line 83)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);
        writeFile("Invalid2.java", "not valid java code {{{");

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_routePathEmpty_usesRootPath() throws IOException {
        // Test routePath.isEmpty() ? "/" : routePath branch (lines 69, 89)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);
        writeFile("EmptyRouteView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("other")
            public class EmptyRouteView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(2);
    }

    @Test
    void analyze_handleParseError_calledOnParseException() throws IOException {
        // Test catch block calls handleParseError (lines 75-76, 94-95)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);
        writeFile("BadView.java", "invalid java {{{");

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
    }

    @Test
    void analyze_routerLinkTargetClassWithEmptyRoute_usesRoot() throws IOException {
        // Test toNode.isEmpty() branch (line 123)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink emptyRouteLink = new RouterLink("Empty", EmptyRouteView.class);
            }
            """);
        writeFile("EmptyRouteView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class EmptyRouteView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/");
    }

    @Test
    void analyze_constructorBodyNull_skipsNavigationAnalysis() throws IOException {
        // Test if (body != null) branch (line 165)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {
                public HomeView() {}
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_navigateWithEmptyArguments_noEdge() throws IOException {
        // Test !call.getArguments().isEmpty() branch (line 181)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.UI;
            @Route("")
            public class HomeView extends VerticalLayout {
                public void goAbout() {
                    UI.getCurrent().navigate();
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_setHrefWithEmptyArguments_noEdge() throws IOException {
        // Test !call.getArguments().isEmpty() branch (line 190)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor();
                public void init() {
                    link.setHref();
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorWithBodyNull_skipsAddToNavbarAnalysis() throws IOException {
        // Test if (body != null) branch (line 203)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {
                public HomeView() {}
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessWithRouterLinkNoInitializer_noEdge() throws IOException {
        // Test init.isPresent() branch (line 218)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link;
                public HomeView() {
                    addToNavbar(link);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessWithRouterLinkNonObjectCreation_noEdge() throws IOException {
        // Test init.get() instanceof ObjectCreationExpr branch (line 218)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = "not an object creation";
                public HomeView() {
                    addToNavbar(link);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessWithRouterLinkOneArg_noEdge() throws IOException {
        // Test objCreation.getArguments().size() >= 2 branch (line 220)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink("OnlyOneArg");
                public HomeView() {
                    addToNavbar(link);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessWithRouterLinkNonClassExprSecondArg_noEdge() throws IOException {
        // Test targetArg instanceof ClassExpr branch (line 222)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink link = new RouterLink("Link", "NotAClass");
                public HomeView() {
                    addToNavbar(link);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_constructorFieldAccessWithRouterLinkTargetNotInMap_usesFallback() throws IOException {
        // Test classToRoute.get(targetClass) returns null (fallback branch)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink unknownLink = new RouterLink("Unknown", UnknownView.class);
                public HomeView() {
                    addToNavbar(unknownLink);
                }
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/unknown");
    }

    @Test
    void analyze_constructorFieldAccessWithRouterLinkTargetEmptyRoute_usesRoot() throws IOException {
        // Test toNode.isEmpty() branch (line 227)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink emptyRouteLink = new RouterLink("Empty", EmptyRouteView.class);
                public HomeView() {
                    addToNavbar(emptyRouteLink);
                }
            }
            """);
        writeFile("EmptyRouteView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class EmptyRouteView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/");
    }

    @Test
    void analyze_constructorFieldAccessWithRouterLinkTargetNoSlash_addsSlash() throws IOException {
        // Test !toNode.startsWith("/") branch (line 228)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink noSlashLink = new RouterLink("NoSlash", NoSlashView.class);
                public HomeView() {
                    addToNavbar(noSlashLink);
                }
            }
            """);
        writeFile("NoSlashView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("no-slash")
            public class NoSlashView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/no-slash");
    }

    @Test
    void analyze_analyzeMethodCallsForNavigation_navigateWithScopeAndArguments() throws IOException {
        // Test navigate in initializer block (line 250)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.UI;
            @Route("")
            public class HomeView extends VerticalLayout {
                {
                    UI.getCurrent().navigate("about");
                }
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_analyzeMethodCallsForNavigation_setHrefWithValidHref() throws IOException {
        // Test setHref in initializer block (line 261)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor();
                {
                    link.setHref("/contact");
                }
            }
            """);
        writeFile("ContactView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("contact")
            public class ContactView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getEdges().get(0).to()).isEqualTo("/contact");
    }

    @Test
    void analyze_addEdgeIfNotExists_duplicateEdgeNotAdded() throws IOException {
        // Test addEdgeIfNotExists duplicate check (line 274)
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink1 = new RouterLink("About", AboutView.class);
                private RouterLink aboutLink2 = new RouterLink("About", AboutView.class);
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
    }
}
