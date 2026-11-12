package com.backendmcp.vaadin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UserFlowAnalyzerTest {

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
    void analyze_emptyDirectory_returnsEmptyReport() {
        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isZero();
        assertThat(report.getTotalEdges()).isZero();
    }

    @Test
    void analyze_singleRouteView_createsNode() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
        assertThat(report.getNodes().get(0).getId()).isEqualTo("/");
    }

    @Test
    void analyze_multipleRouteViews_createsNodes() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class HomeView extends VerticalLayout {}
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(2);
    }

    @Test
    void analyze_routerLinkField_createsEdge() throws IOException {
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
        assertThat(report.getEdges().get(0).from()).isEqualTo("/");
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_routerLinkWithNormalAnnotation_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route(value = "")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
    }

    @Test
    void analyze_routerLinkWithPathAttribute_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route(path = "")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(path = "about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
    }

    @Test
    void analyze_anchorFieldWithHref_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor aboutAnchor = new Anchor("About", "/about");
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
        assertThat(report.getEdges().get(0).to()).isEqualTo("/About");
    }

    @Test
    void analyze_anchorWithRelativeHref_createsEdgeWithLeadingSlash() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor aboutAnchor = new Anchor("About", "about");
            }
            """);
        writeFile("AboutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("about")
            public class AboutView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getEdges().get(0).to()).isEqualTo("/About");
    }

    @Test
    void analyze_anchorWithHttpHref_ignoresExternalLinks() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor external = new Anchor("External", "https://example.com");
            }
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(1);
    }

    @Test
    void analyze_navigateCallInMethod_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.UI;
            @Route("")
            public class HomeView extends VerticalLayout {
                public void goToAbout() {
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
        assertThat(report.getEdges().get(0).from()).isEqualTo("/");
        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_navigateCallWithAbsolutePath_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.UI;
            @Route("")
            public class HomeView extends VerticalLayout {
                public void goToAbout() {
                    UI.getCurrent().navigate("/about");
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

        assertThat(report.getEdges().get(0).to()).isEqualTo("/about");
    }

    @Test
    void analyze_anchorSetHrefInMethod_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link;
                public void init() {
                    link.setHref("/about");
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

        // setHref is processed once (no longer double-processed)
        assertThat(report.getTotalEdges()).isEqualTo(1);
    }

    @Test
    void analyze_anchorSetHrefInConstructor_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor();
                public HomeView() {
                    link.setHref("/about");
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
    void analyze_anchorSetHrefInInitializerBlock_createsEdge() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private Anchor link = new Anchor();
                {
                    link.setHref("/about");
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
    void analyze_addToNavbarWithRouterLinkField_createsEdge() throws IOException {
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
    void analyze_routerLinkTargetNotFound_usesFallback() throws IOException {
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
        assertThat(report.getEdges().get(0).to()).contains("unknown");
    }

    @Test
    void analyze_multipleEdgesFromSameSource_createsAllEdges() throws IOException {
        writeFile("HomeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            import com.vaadin.flow.component.html.Anchor;
            @Route("")
            public class HomeView extends VerticalLayout {
                private RouterLink aboutLink = new RouterLink("About", AboutView.class);
                private RouterLink contactLink = new RouterLink("Contact", ContactView.class);
                private Anchor helpAnchor = new Anchor("Help", "/help");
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
        writeFile("HelpView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("help")
            public class HelpView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalEdges()).isEqualTo(3);
    }

    @Test
    void analyze_nonRouteClass_ignored() throws IOException {
        writeFile("Component.java", """
            package com.example;
            public class Component extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isZero();
    }

    @Test
    void analyze_invalidJavaFile_skipsGracefully() throws IOException {
        writeFile("Invalid.java", "not valid java");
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
    void analyze_subDirectory_findsViews() throws IOException {
        Path subDir = tempDir.resolve("sub");
        Files.createDirectories(subDir);
        Files.writeString(subDir.resolve("SubView.java"), """
            package com.example.sub;
            import com.vaadin.flow.router.Route;
            @Route("sub")
            public class SubView extends VerticalLayout {}
            """);

        UserFlowReport report = analyzer.analyze(tempDir);

        assertThat(report.getTotalNodes()).isEqualTo(1);
        assertThat(report.getNodes().get(0).getId()).isEqualTo("/sub");
    }

    @Test
    void toMermaid_emptyReport_returnsHeader() {
        UserFlowReport report = new UserFlowReport(List.of(), List.of());

        String mermaid = report.toMermaid();

        assertThat(mermaid).isEqualTo("flowchart TD\n");
    }

    @Test
    void toMermaid_withNodesAndEdges_generatesDiagram() throws IOException {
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

        String mermaid = report.toMermaid();

        assertThat(mermaid).contains("flowchart TD");
        assertThat(mermaid).contains("/");
        assertThat(mermaid).contains("about");
    }
}