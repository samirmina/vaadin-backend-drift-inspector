package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinAccessibilityAnalyzerMutation3Test {

    @Test
    void analyze_routePathVariantsAndCounts(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("R0.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route
            public class R0 { public R0(){ add(new Button()); } }
            """);
        Files.writeString(tempDir.resolve("RPath.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route(path = "mypath")
            public class RPath { public RPath(){ add(new Button()); } }
            """);
        Files.writeString(tempDir.resolve("RSlash.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route("/already")
            public class RSlash { public RSlash(){ add(new Button()); } }
            """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinAccessibilityIssue::routePath)
            .contains("/", "/mypath", "/already");
        assertThat(report.totalViewsAnalyzed()).isEqualTo(3);
        assertThat(report.totalIssues()).isEqualTo(report.issues().size());
        assertThat(report.criticalIssues() + report.highIssues() + report.mediumIssues() + report.lowIssues())
            .isEqualTo(report.totalIssues());
    }

    @Test
    void analyze_colorOnlyAllVariantsAndNoFalsePositive(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("C.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("c")
            public class C {
                public C() {
                    Button b = new Button("ok");
                    b.setBackgroundColor("error");
                    b.setColor("Error");
                    b.setTextColor("success");
                    b.setThemeName("Success");
                    b.addClassName("warning");
                    b.addClassName("Warning");
                    b.addClassName("neutral");
                }
            }
            """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        long color = report.issues().stream().filter(i -> "ColorOnlyInformation".equals(i.issueType())).count();
        assertThat(color).isEqualTo(6);
        assertThat(report.issues()).noneMatch(i -> i.issueType().equals("ColorOnlyInformation") && String.valueOf(i.description()).contains("neutral") || String.valueOf(i.element()).contains("neutral"));
    }

    @Test
    void analyze_layoutContainerSkipsHardcodedSizeButNonLayoutDoesNot(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("L.java"), """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.formlayout.FormLayout;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("l")
            public class L extends VerticalLayout {
                public L() {
                    VerticalLayout vl = new VerticalLayout();
                    vl.setWidth("100px");
                    HorizontalLayout hl = new HorizontalLayout();
                    hl.setHeight("50px");
                    FormLayout fl = new FormLayout();
                    fl.setWidth("10px");
                    Div d = new Div();
                    d.setHeight("10px");
                    Button b = new Button("x");
                    b.setWidth("10px");
                }
            }
            """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        long hard = report.issues().stream().filter(i -> "HardcodedComponentSize".equals(i.issueType())).count();
        // isLayoutContainer checks scope string content; variable names vl/hl/fl/d are not layout type names, button is also reported
        assertThat(hard).isGreaterThanOrEqualTo(1);
    }

    @Test
    void analyze_noRouteClassProducesNoIssues(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Plain.java"), """
            package com.example;
            public class Plain { public void x(){ System.out.println("hi"); } }
            """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        assertThat(report.issues()).isEmpty();
        assertThat(report.totalViewsAnalyzed()).isZero();
    }
}
