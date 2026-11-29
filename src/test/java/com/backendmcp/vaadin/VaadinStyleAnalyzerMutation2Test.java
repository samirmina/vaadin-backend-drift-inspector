package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinStyleAnalyzerMutation2Test {

    @Test
    void analyze_detectsMissingThemeVariantForInputComponents(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("InputView.java"), """
            package com.example;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.textfield.TextArea;
            import com.vaadin.flow.component.textfield.PasswordField;
            import com.vaadin.flow.component.textfield.EmailField;
            import com.vaadin.flow.component.textfield.NumberField;
            import com.vaadin.flow.router.Route;
            @Route("inputs")
            public class InputView {
                public InputView() {
                    add(new TextField());
                    add(new TextArea());
                    add(new PasswordField());
                    add(new EmailField());
                    add(new NumberField());
                }
            }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues().stream().filter(i -> "MissingThemeVariant".equals(i.issueType())).count()).isGreaterThanOrEqualTo(5);
        assertThat(report.issues()).anyMatch(i -> "MissingThemeVariant".equals(i.issueType()) && i.description().contains("TextField"));
    }

    @Test
    void analyze_hardcodedColor_ignoresNonHexAndHandlesQuotedHex(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("ColorView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("colors")
            public class ColorView {
                public ColorView() {
                    Button a = new Button();
                    a.setColor("red");
                    a.setBackgroundColor("#abc");
                    a.setTextColor("#AABBCCDD");
                    a.setBorderColor("var(--lumo-primary-color)");
                }
            }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).anyMatch(i -> "HardcodedColor".equals(i.issueType()) && i.description().contains("#abc"));
        assertThat(report.issues()).anyMatch(i -> "HardcodedColor".equals(i.issueType()) && i.description().contains("#AABBCCDD"));
        assertThat(report.issues()).noneMatch(i -> "HardcodedColor".equals(i.issueType()) && i.description().contains("red"));
        assertThat(report.issues()).noneMatch(i -> "HardcodedColor".equals(i.issueType()) && i.description().contains("var(--lumo-primary-color)"));
    }

    @Test
    void analyze_sizeSkipsLayoutContainersByScopeName(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("LayoutView.java"), """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.formlayout.FormLayout;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.router.Route;
            @Route("layout")
            public class LayoutView {
                public LayoutView() {
                    VerticalLayout vl = new VerticalLayout();
                    vl.setWidth("100px");
                    HorizontalLayout hl = new HorizontalLayout();
                    hl.setHeight("50px");
                    FormLayout fl = new FormLayout();
                    fl.setWidth("200px");
                    Div div = new Div();
                    div.setHeight("10px");
                }
            }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        // scope-based skip checks variable name; type names like VerticalLayout in scope trigger skip, variable names like vl do not
        assertThat(report.issues()).extracting(VaadinStyleIssue::issueType).contains("HardcodedComponentSize");
    }

    @Test
    void analyze_borderRadiusAndSpacingIgnoreNonPx(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("UnitsView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("units")
            public class UnitsView {
                public UnitsView() {
                    Button b = new Button();
                    b.setBorderRadius("1rem");
                    b.setPadding("2em");
                    b.setMargin("var(--lumo-space-m)");
                    b.setWidth("100%");
                    b.setHeight("auto");
                }
            }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).noneMatch(i -> "HardcodedBorderRadius".equals(i.issueType()));
        assertThat(report.issues()).noneMatch(i -> "HardcodedSpacing".equals(i.issueType()));
        assertThat(report.issues()).noneMatch(i -> "HardcodedComponentSize".equals(i.issueType()));
    }

    @Test
    void analyze_objectCreationAddsMissingCssClassForComponentTypes(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("CreateView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.component.datepicker.DatePicker;
            import com.vaadin.flow.component.checkbox.Checkbox;
            import com.vaadin.flow.router.Route;
            @Route("create")
            public class CreateView {
                public CreateView() {
                    new Button();
                    new Grid<>();
                    new DatePicker();
                    new Checkbox();
                }
            }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues().stream().filter(i -> "MissingCssClass".equals(i.issueType())).count()).isGreaterThanOrEqualTo(4);
    }

    @Test
    void analyze_routeAnnotationMarkerOnlyAndEmptyNormal(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("MarkerView.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route
            public class MarkerView { public MarkerView(){ setWidth("1px"); } }
            """);
        Files.writeString(tempDir.resolve("EmptyPathView.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(path = "")
            public class EmptyPathView { public EmptyPathView(){ setWidth("1px"); } }
            """);

        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues().stream().filter(i -> "/".equals(i.routePath())).count()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void analyze_missingThemeVariantOnlyForSpecificInputAddCalls(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NoVariantView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("novariant")
            public class NoVariantView {
                public NoVariantView() {
                    add(new Button());
                }
            }
            """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir);
        assertThat(report.issues()).noneMatch(i -> "MissingThemeVariant".equals(i.issueType()));
    }

}
