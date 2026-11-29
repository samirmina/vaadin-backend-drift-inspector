package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinLayoutAnalyzerMutation2Test {

    @Test
    void analyze_hardcodedSizeDetectsNumericLiteral(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NumericView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("num")
            public class NumericView {
                public NumericView() {
                    Button b = new Button();
                    b.setWidth(100);
                    b.setHeight(50);
                }
            }
            """);
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.issues()).anyMatch(i -> "HardcodedSize".equals(i.issueType()) && i.description().contains("setWidth"));
        assertThat(report.issues()).anyMatch(i -> "HardcodedSize".equals(i.issueType()) && i.description().contains("setHeight"));
    }

    @Test
    void analyze_missingAlignmentAndDirectionOnlyForLayoutContainers(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("ContainerView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("container")
            public class ContainerView {
                public ContainerView() {
                    Button b = new Button();
                    b.getStyle();
                    VerticalLayout vl = new VerticalLayout();
                    vl.getElement();
                }
            }
            """);
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.issues()).anyMatch(i -> "MissingAlignment".equals(i.issueType()) || "LayoutSizing".equals(i.issueType()));
        assertThat(report.totalIssues()).isGreaterThan(0);
    }

    @Test
    void analyze_iconAlignmentOnlyWhenIconArgument(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("IconView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.router.Route;
            @Route("icon")
            public class IconView {
                public IconView() {
                    HorizontalLayout hl = new HorizontalLayout();
                    hl.add(new Icon());
                    hl.add(new Button());
                }
            }
            """);
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.issues().stream().filter(i -> "IconAlignment".equals(i.issueType())).count()).isGreaterThanOrEqualTo(1);
        assertThat(report.issues()).anyMatch(i -> "IconAlignment".equals(i.issueType()) && i.element().contains("add"));
    }

    @Test
    void analyze_navigationPlacementForTabsTabBarAppBar(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NavView.java"), """
            package com.example;
            import com.vaadin.flow.component.tabs.Tabs;
            import com.vaadin.flow.router.Route;
            @Route("nav")
            public class NavView {
                public NavView() {
                    new Tabs();
                }
            }
            """);
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.issues()).anyMatch(i -> "NavigationPlacement".equals(i.issueType()) && i.severity().equals("High"));
    }

    @Test
    void analyze_layoutCreationAddsLayoutSizingIssue(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("SizingView.java"), """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.formlayout.FormLayout;
            import com.vaadin.flow.router.Route;
            @Route("sizing")
            public class SizingView {
                public SizingView() {
                    new VerticalLayout();
                    new HorizontalLayout();
                    new FormLayout();
                }
            }
            """);
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.issues().stream().filter(i -> "LayoutSizing".equals(i.issueType())).count()).isGreaterThanOrEqualTo(3);
    }

    @Test
    void analyze_routePathSingleMemberAndEmpty(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Single.java"), """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("single")
            public class Single { public Single(){ new VerticalLayout().setWidth("1px"); } }
            """);
        Files.writeString(tempDir.resolve("Empty.java"), """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class Empty { public Empty(){ new VerticalLayout().setWidth("1px"); } }
            """);
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinLayoutIssue::routePath).contains("/single", "/");
    }

    @Test
    void analyze_ignoresNonRouteAndParseErrors(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NoRoute.java"), "package com.example; public class NoRoute { void m(){ new Object(); } }");
        Files.writeString(tempDir.resolve("Broken.java"), "package com.example; public class Broken {");
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir);
        assertThat(report.totalViewsAnalyzed()).isZero();
        assertThat(report.hasIssues()).isFalse();
    }

}
