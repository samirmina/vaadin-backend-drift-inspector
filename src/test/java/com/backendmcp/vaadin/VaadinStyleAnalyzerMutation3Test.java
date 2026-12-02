package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinStyleAnalyzerMutation3Test {

    @Test
    void routeNormalizationAndCounts(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("R0.java"), """
            package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.button.Button;
            @Route public class R0 { public R0(){ new Button(); } }
            """);
        Files.writeString(tempDir.resolve("R1.java"), """
            package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.button.Button;
            @Route("") public class R1 { public R1(){ new Button(); } }
            """);
        Files.writeString(tempDir.resolve("R2.java"), """
            package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.button.Button;
            @Route(path="mypath") public class R2 { public R2(){ new Button(); } }
            """);
        Files.writeString(tempDir.resolve("R3.java"), """
            package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.button.Button;
            @Route("/already") public class R3 { public R3(){ new Button(); } }
            """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinStyleIssue::routePath).contains("/", "/mypath", "/already");
        assertThat(report.totalViewsAnalyzed()).isGreaterThanOrEqualTo(4);
        assertThat(report.totalIssues()).isEqualTo(report.issues().size());
        assertThat(report.criticalIssues()+report.highIssues()+report.mediumIssues()+report.lowIssues()).isEqualTo(report.totalIssues());
    }

    @Test
    void missingThemeVariantOnlyForInputAddCalls(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("V.java"), """
            package com.example;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("v")
            public class V {
                public V() {
                    add(new Button("ok"));
                    add(new TextField());
                }
            }
            """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        long mtv = report.issues().stream().filter(i -> "MissingThemeVariant".equals(i.issueType())).count();
        assertThat(mtv).isGreaterThanOrEqualTo(1);
        assertThat(report.issues()).anyMatch(i -> "MissingThemeVariant".equals(i.issueType()) && i.description().contains("TextField"));
    }

    @Test
    void hardcodedSpacingAndBorderRadiusPxOnly(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("V2.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("v2")
            public class V2 {
                public V2() {
                    Button b = new Button();
                    b.setBorderRadius("4px");
                    b.setPadding("8px");
                    b.setMargin("10px");
                    b.setPadding("1rem");
                    b.setBorderRadius("var(--r)");
                }
            }
            """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues().stream().filter(i -> "HardcodedBorderRadius".equals(i.issueType())).count()).isGreaterThanOrEqualTo(1);
        assertThat(report.issues().stream().filter(i -> "HardcodedSpacing".equals(i.issueType())).count()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void noRouteProducesNoIssues(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Plain.java"), "package com.example; public class Plain { }");
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).isEmpty();
        assertThat(report.totalViewsAnalyzed()).isZero();
    }
}
