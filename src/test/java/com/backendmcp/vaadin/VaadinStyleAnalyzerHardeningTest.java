package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinStyleAnalyzerHardeningTest {

    @Test
    void nonRouteClassIsIgnored(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Plain.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            public class Plain {
                public Plain() { new Button(); }
            }
            """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.totalViewsAnalyzed()).isZero();
        assertThat(report.issues()).isEmpty();
    }

    @Test
    void routePathVariantsAndEmpty(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("R0.java"), """
            package com.example; import com.vaadin.flow.router.Route;
            @Route public class R0 { public R0(){ setWidth("1px"); } }
            """);
        Files.writeString(tempDir.resolve("R1.java"), """
            package com.example; import com.vaadin.flow.router.Route;
            @Route("") public class R1 { public R1(){ setWidth("1px"); } }
            """);
        Files.writeString(tempDir.resolve("R2.java"), """
            package com.example; import com.vaadin.flow.router.Route;
            @Route(value="home") public class R2 { public R2(){ setWidth("1px"); } }
            """);
        Files.writeString(tempDir.resolve("R3.java"), """
            package com.example; import com.vaadin.flow.router.Route;
            @Route(path="dash") public class R3 { public R3(){ setWidth("1px"); } }
            """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.totalViewsAnalyzed()).isEqualTo(4);
        assertThat(report.issues()).extracting(VaadinStyleIssue::routePath)
            .contains("/", "/home", "/dash");
    }

    @Test
    void missingCssClassOnlyForComponentTypes(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("V.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.textfield.TextField;
            @Route("v")
            public class V {
                public V() {
                    new Button();
                    new TextField();
                    new Object();
                }
            }
            """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).filteredOn(i -> "MissingCssClass".equals(i.issueType()))
            .extracting(VaadinStyleIssue::element)
            .contains("Button", "TextField")
            .doesNotContain("Object");
    }

    @Test
    void themeVariantDetectedOnInputInAdd(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("V.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.button.Button;
            @Route("v")
            public class V {
                public V() { add(new TextField()); add(new Button()); }
            }
            """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).filteredOn(i -> "MissingThemeVariant".equals(i.issueType()))
            .allSatisfy(i -> assertThat(i.element()).contains("TextField"));
        assertThat(report.issues()).noneMatch(i -> "MissingThemeVariant".equals(i.issueType()) && i.element().contains("Button"));
    }

    @Test
    void hardcodedChecksOnlyPxAndHex(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("V.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            @Route("v")
            public class V {
                public V() {
                    Button b = new Button();
                    b.setColor("var(--lumo-primary)");
                    b.setBorderRadius("var(--r)");
                    b.setPadding("1rem");
                    b.setWidth("100%");
                    b.setBorderRadius("2px");
                    b.setPadding("4px");
                    b.setWidth("10px");
                    b.setColor("#abc");
                }
            }
            """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).filteredOn(i -> "HardcodedColor".equals(i.issueType()))
            .hasSizeGreaterThanOrEqualTo(1)
            .allSatisfy(i -> assertThat(i.description()).contains("#abc"));
        assertThat(report.issues()).filteredOn(i -> "HardcodedBorderRadius".equals(i.issueType()))
            .anyMatch(i -> i.description().contains("2px"));
        assertThat(report.issues()).filteredOn(i -> "HardcodedSpacing".equals(i.issueType()))
            .anyMatch(i -> i.description().contains("4px"));
        assertThat(report.issues()).filteredOn(i -> "HardcodedComponentSize".equals(i.issueType()))
            .anyMatch(i -> i.description().contains("10px"));
        assertThat(report.issues()).noneMatch(i -> "HardcodedColor".equals(i.issueType()) && i.description().contains("var(--lumo-primary)"));
        assertThat(report.issues()).noneMatch(i -> "HardcodedBorderRadius".equals(i.issueType()) && i.description().contains("var(--r)"));
        assertThat(report.issues()).noneMatch(i -> "HardcodedSpacing".equals(i.issueType()) && i.description().contains("1rem"));
        assertThat(report.issues()).noneMatch(i -> "HardcodedComponentSize".equals(i.issueType()) && i.description().contains("100%"));
    }

    @Test
    void countsAndHasIssuesConsistent(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("V.java"), """
            package com.example; import com.vaadin.flow.router.Route;
            @Route("v") public class V { public V(){ setWidth("1px"); setColor("#fff"); } }
            """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.hasIssues()).isTrue();
        assertThat(report.totalIssues()).isEqualTo(report.issues().size());
        assertThat(report.criticalIssues()+report.highIssues()+report.mediumIssues()+report.lowIssues())
            .isEqualTo(report.totalIssues());
    }
}
