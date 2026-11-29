package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinAccessibilityAnalyzerMutation2Test {

    @Test
    void analyze_routeAndAddPatterns(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("V.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.router.Route;
            @Route(value = "home")
            public class V {
                public V() {
                    add(new Button("ok"));
                    add(new Icon());
                    add(new Anchor());
                    add(new com.vaadin.flow.component.button.Button());
                    add(new com.vaadin.flow.component.icon.Icon());
                    add(new com.vaadin.flow.component.html.Anchor());
                    add("text");
                }
            }
            """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        assertThat(report.issues()).anyMatch(i -> i.issueType().equals("MissingAriaLabel"));
        assertThat(report.issues()).anyMatch(i -> "/home".equals(i.routePath()) || "home".equals(i.routePath()) || i.routePath().endsWith("/home"));
    }

    @Test
    void analyze_colorAndFocusPatterns(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("V2.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("c")
            public class V2 {
                public V2() {
                    Button b = new Button("b");
                    b.setBackgroundColor("error");
                    b.setColor("success");
                    b.setTextColor("warning");
                    b.setThemeName("Error");
                    b.addClassName("Success");
                    b.setTabIndex(1);
                }
            }
            """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        assertThat(report.issues()).anyMatch(i -> i.issueType().equals("ColorOnlyInformation"));
        assertThat(report.issues()).anyMatch(i -> i.issueType().equals("CustomTabIndex"));
    }

    @Test
    void analyze_nonMatchingCallsIgnored(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("V3.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("n")
            public class V3 extends VerticalLayout {
                public V3() {
                    Button b = new Button("ok");
                    b.setWidth("10px");
                    b.setHeight("20px");
                    setWidth("100px");
                    b.getElement().setAttribute("x","y");
                }
            }
            """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        assertThat(report.issues()).noneMatch(i -> i.issueType().equals("ColorOnlyInformation"));
        assertThat(report.issues().stream().filter(i -> i.issueType().equals("HardcodedComponentSize")).count()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void analyze_routeSingleMemberAndEmpty(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("R1.java"), """
            package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.button.Button;
            @Route("") public class R1 { public R1(){ add(new Button()); } }
            """);
        Files.writeString(tempDir.resolve("R2.java"), """
            package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.button.Button;
            @Route(value="") public class R2 { public R2(){ add(new Button()); } }
            """);
        Files.writeString(tempDir.resolve("R3.java"), """
            package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.button.Button;
            @Route("x") public class R3 { public R3(){ add(new Button()); } }
            """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir);
        assertThat(report.issues()).extracting(VaadinAccessibilityIssue::routePath).contains("/", "/x");
    }
}
