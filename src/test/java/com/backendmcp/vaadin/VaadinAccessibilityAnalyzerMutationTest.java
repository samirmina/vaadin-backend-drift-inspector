package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinAccessibilityAnalyzerMutationTest {

    @Test
    void analyze_detectsAccessibilityIssues(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("A11yView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.router.Route;
            @Route("a11y")
            public class A11yView {
                private Button b = new Button();
                private Icon i = new Icon();
                public A11yView() {
                    b.setWidth("10px");
                    add(b);
                    b.setTabIndex(-1);
                    b.setBackgroundColor("error");
                }
            }
            """);

        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        assertThat(report.totalIssues()).isGreaterThan(0);
        assertThat(report.issues()).extracting(VaadinAccessibilityIssue::issueType)
            .contains("ButtonWithoutAccessibleName", "IconWithoutAccessibleName", "HardcodedComponentSize", "CustomTabIndex", "ColorOnlyInformation");
        // "add(b)" where b is a variable does not trigger MissingAriaLabel (arg string has no Button/Icon/Link literal)
        assertThat(report.issues()).extracting(VaadinAccessibilityIssue::issueType)
            .doesNotContain("MissingAriaLabel");
    }

    @Test
    void analyze_skipsNonRouteAndBroken(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NoRoute.java"), "package com.example; public class NoRoute { }");
        Files.writeString(tempDir.resolve("Broken.java"), "package com.example; public class Broken {");
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        assertThat(report.totalViewsAnalyzed()).isZero();
        assertThat(report.issues()).isEmpty();
        assertThat(report.hasIssues()).isFalse();
        assertThat(report.toSummary()).contains("No accessibility issues found");
    }

    @Test
    void analyze_routeVariantsAndSummary(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("RootView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route
            public class RootView { public RootView(){ add(new Button()); } }
            """);
        Files.writeString(tempDir.resolve("PathView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route(path = "p")
            public class PathView { public PathView(){ add(new Button()); } }
            """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinAccessibilityIssue::routePath).contains("/", "/p");
        assertThat(report.toSummary()).contains("Vaadin Accessibility Analysis Report").contains("Issues:");
        assertThat(report.totalIssues()).isEqualTo(report.criticalIssues() + report.highIssues() + report.mediumIssues() + report.lowIssues());
    }

    @Test
    void analyze_methodAndInitializerAndFieldPatterns(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("ComplexA11y.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("complex")
            public class ComplexA11y {
                private Icon fieldIcon = new Icon();
                {
                    Button b = new Button();
                    b.setWidth("12px");
                }
                public void build() {
                    add(new Button());
                }
            }
            """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinAccessibilityIssue::issueType)
            .contains("IconWithoutAccessibleName", "ButtonWithoutAccessibleName", "HardcodedComponentSize");
    }
}

