package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinLayoutAnalyzerMutationTest {

    @Test
    void analyze_detectsLayoutIssues(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("LayoutView.java"), """
            package com.example;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.tabs.Tabs;
            import com.vaadin.flow.router.Route;
            @Route("layout")
            public class LayoutView {
                public LayoutView() {
                    VerticalLayout layout = new VerticalLayout();
                    layout.setWidth("100px");
                    layout.add(new Icon());
                    Tabs tabs = new Tabs();
                }
            }
            """);

        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.totalIssues()).isGreaterThan(0);
        assertThat(report.issues()).extracting(VaadinLayoutIssue::issueType)
            .contains("HardcodedSize", "IconAlignment", "NavigationPlacement", "LayoutSizing");
        assertThat(report.criticalIssues() + report.highIssues() + report.mediumIssues() + report.lowIssues())
            .isEqualTo(report.totalIssues());
        assertThat(report.totalViewsAnalyzed()).isGreaterThan(0);
        assertThat(report.hasIssues()).isTrue();

        VaadinLayoutIssue size = report.issues().stream().filter(i -> "HardcodedSize".equals(i.issueType())).findFirst().orElseThrow();
        assertThat(size.severity()).isEqualTo("Medium");
        assertThat(size.routePath()).isEqualTo("/layout");
        assertThat(size.description()).contains("100px");
        assertThat(size.suggestion()).contains("setWidthFull");
    }

    @Test
    void analyze_skipsNonRouteAndBroken(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NoRoute.java"), "package com.example; public class NoRoute { }");
        Files.writeString(tempDir.resolve("Broken.java"), "package com.example; public class Broken {");
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.totalViewsAnalyzed()).isZero();
        assertThat(report.issues()).isEmpty();
        assertThat(report.hasIssues()).isFalse();
        assertThat(report.toSummary()).contains("No layout issues found");
    }

    @Test
    void analyze_routeVariantsAndSummary(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("RootView.java"), """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route
            public class RootView { public RootView(){ new VerticalLayout().setWidth("1px"); } }
            """);
        Files.writeString(tempDir.resolve("PathView.java"), """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route(path = "p")
            public class PathView { public PathView(){ new VerticalLayout().setWidth("1px"); } }
            """);
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinLayoutIssue::routePath).contains("/", "/p");
        assertThat(report.toSummary()).contains("Vaadin Layout Analysis Report").contains("Issues:");
        assertThat(report.totalIssues()).isEqualTo(report.criticalIssues() + report.highIssues() + report.mediumIssues() + report.lowIssues());
    }

    @Test
    void analyze_initializerAndFieldPatterns(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("ComplexLayout.java"), """
            package com.example;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("complex")
            public class ComplexLayout {
                private VerticalLayout fieldLayout = new VerticalLayout();
                {
                    VerticalLayout init = new VerticalLayout();
                    init.setWidth("10px");
                }
                public void build() {
                    fieldLayout.add(new Icon());
                }
            }
            """);
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinLayoutIssue::issueType)
            .contains("HardcodedSize", "LayoutSizing");
    }
}

