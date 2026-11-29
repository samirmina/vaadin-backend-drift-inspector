package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinStyleAnalyzerMutationTest {

    @Test
    void analyze_detectsHardcodedColorBorderSpacingSizeAndMissingCssClass(@TempDir Path tempDir) throws Exception {
        Path view = tempDir.resolve("StyleView.java");
        Files.writeString(view, """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            @Route("style")
            public class StyleView {
                public StyleView() {
                    Button b = new Button();
                    b.setColor("#fff");
                    b.setBorderRadius("4px");
                    b.setPadding("8px");
                    b.setWidth("100px");
                    add(new TextField());
                }
            }
            """);

        VaadinStyleAnalyzer analyzer = new VaadinStyleAnalyzer();
        VaadinStyleReport report = analyzer.analyze(tempDir);

        assertThat(report.totalIssues()).isGreaterThan(0);
        assertThat(report.issues()).extracting(VaadinStyleIssue::issueType)
            .contains("HardcodedColor", "HardcodedBorderRadius", "HardcodedSpacing", "HardcodedComponentSize", "MissingThemeVariant", "MissingCssClass");
        assertThat(report.criticalIssues() + report.highIssues() + report.mediumIssues() + report.lowIssues())
            .isEqualTo(report.totalIssues());
        assertThat(report.totalViewsAnalyzed()).isGreaterThan(0);
        assertThat(report.hasIssues()).isTrue();

        VaadinStyleIssue color = report.issues().stream().filter(i -> "HardcodedColor".equals(i.issueType())).findFirst().orElseThrow();
        assertThat(color.severity()).isEqualTo("High");
        assertThat(color.routePath()).isEqualTo("/style");
        assertThat(color.viewClass()).contains("StyleView");
        assertThat(color.description()).contains("#fff");
        assertThat(color.element()).contains("setColor");
        assertThat(color.suggestion()).contains("theme");

        VaadinStyleIssue border = report.issues().stream().filter(i -> "HardcodedBorderRadius".equals(i.issueType())).findFirst().orElseThrow();
        assertThat(border.severity()).isEqualTo("Medium");
        assertThat(border.description()).contains("4px");
        VaadinStyleIssue spacing = report.issues().stream().filter(i -> "HardcodedSpacing".equals(i.issueType())).findFirst().orElseThrow();
        assertThat(spacing.severity()).isEqualTo("Medium");
        assertThat(spacing.description()).contains("8px");
        VaadinStyleIssue size = report.issues().stream().filter(i -> "HardcodedComponentSize".equals(i.issueType())).findFirst().orElseThrow();
        assertThat(size.severity()).isEqualTo("Medium");
        assertThat(size.description()).contains("100px");
    }

    @Test
    void analyze_skipsNonRouteClassAndHandlesParseErrors(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NoRoute.java"), "package com.example; public class NoRoute { void m(){ new Object(); } }");
        Files.writeString(tempDir.resolve("Broken.java"), "package com.example; public class Broken {");

        VaadinStyleAnalyzer analyzer = new VaadinStyleAnalyzer();
        VaadinStyleReport report = analyzer.analyze(tempDir);

        assertThat(report.totalViewsAnalyzed()).isZero();
        assertThat(report.issues()).isEmpty();
        assertThat(report.hasIssues()).isFalse();
        assertThat(report.toSummary()).contains("No styling issues found");
    }

    @Test
    void analyze_routeWithoutValue_reportsHardcodedSizeWithRootRoute(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("RootView.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route
            public class RootView {
                public RootView() {
                    setWidth("10px");
                }
            }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).anyMatch(i -> "HardcodedComponentSize".equals(i.issueType()));
        assertThat(report.issues()).anyMatch(i -> "/".equals(i.routePath()));
        assertThat(report.totalViewsAnalyzed()).isEqualTo(1);
    }

    @Test
    void analyze_detectsMethodBodyInitializerAndFieldInitializerPatterns(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("ComplexView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route(value = "complex")
            public class ComplexView {
                {
                    Button initBtn = new Button();
                    initBtn.setBackgroundColor("#aabbcc");
                }
                public void build() {
                    VerticalLayout layout = new VerticalLayout();
                    layout.setBorder("1px");
                }
            }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinStyleIssue::issueType)
            .contains("HardcodedColor", "HardcodedBorderRadius", "MissingCssClass");
        assertThat(report.issues()).anyMatch(i -> i.routePath().equals("/complex"));
        assertThat(report.toSummary()).contains("Vaadin Styling Analysis Report").contains("Issues:");
    }

    @Test
    void analyze_reportsSizingAndSpacingPatterns(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("CleanView.java"), """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route(path = "clean")
            public class CleanView {
                public CleanView() {
                    VerticalLayout layout = new VerticalLayout();
                    layout.setWidth("100px");
                    layout.setHeight("200px");
                    layout.setPadding("16px");
                    layout.setMargin("8px");
                    layout.setBorderRadius("4px");
                }
            }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinStyleIssue::issueType)
            .contains("HardcodedSpacing", "HardcodedBorderRadius");
        // scope is the variable name, so layout-container size skipping by type name does not apply here
        assertThat(report.issues()).extracting(VaadinStyleIssue::issueType)
            .contains("HardcodedComponentSize");
    }


    @Test
    void analyze_routeAnnotationVariants(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("PathView.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(path = "by-path")
            public class PathView { public PathView(){ setWidth("5px"); } }
            """);
        Files.writeString(tempDir.resolve("SingleView.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("single")
            public class SingleView { public SingleView(){ setWidth("5px"); } }
            """);
        Files.writeString(tempDir.resolve("EmptyView.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class EmptyView { public EmptyView(){ setWidth("5px"); } }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinStyleIssue::routePath)
            .contains("/by-path", "/single", "/");
    }

    @Test
    void analyze_reportCountsBySeverity(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("CountsView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("counts")
            public class CountsView {
                public CountsView() {
                    Button b = new Button();
                    b.setColor("#123456");
                    b.setBorderRadius("2px");
                    b.setPadding("2px");
                    b.setWidth("2px");
                    add(new Button());
                }
            }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.totalIssues()).isEqualTo(
            report.criticalIssues() + report.highIssues() + report.mediumIssues() + report.lowIssues());
        assertThat(report.highIssues()).isGreaterThan(0);
        assertThat(report.mediumIssues()).isGreaterThan(0);
        assertThat(report.lowIssues()).isGreaterThan(0);
        assertThat(report.criticalIssues()).isZero();
    }
}

