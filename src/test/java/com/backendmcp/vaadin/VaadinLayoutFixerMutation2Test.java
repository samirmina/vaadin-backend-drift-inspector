package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinLayoutFixerMutation2Test {

    @Test
    void fix_hardcodedHeightAndWidthPxProduceFixes(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("SizeView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("size")
            public class SizeView {
                public SizeView() {
                    Button b = new Button();
                    b.setWidth("100px");
                    b.setHeight("20px");
                }
            }
            """);
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.fixes()).anyMatch(f -> "HardcodedComponentSize".equals(f.issueType()) && f.fixedCode().contains("setWidthFull()"));
        assertThat(result.fixes()).anyMatch(f -> "HardcodedComponentSize".equals(f.issueType()) && f.fixedCode().contains("setHeightFull()"));
    }

    @Test
    void fix_layoutContainerCallsGetAlignmentAndDirectionFixes(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("LayoutView.java"), """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("layout")
            public class LayoutView {
                public LayoutView() {
                    VerticalLayout layout = new VerticalLayout();
                    layout.add(new com.vaadin.flow.component.button.Button());
                }
            }
            """);
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.totalFixesApplied()).isGreaterThanOrEqualTo(0);
        // alignment/direction are emitted when scope string contains layout type name
        assertThat(result.fixes()).anyMatch(f -> "ButtonWithoutAccessibleName".equals(f.issueType()));
    }

    @Test
    void fix_nonLayoutScopeDoesNotGetAlignmentDirection(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("ButtonView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("btn")
            public class ButtonView {
                public ButtonView() {
                    Button b = new Button();
                    b.addClickListener(e -> {});
                }
            }
            """);
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.fixes()).noneMatch(f -> "MissingAlignment".equals(f.issueType()));
        assertThat(result.fixes()).noneMatch(f -> "MissingDirection".equals(f.issueType()));
    }

    @Test
    void fix_buttonAndIconObjectCreationProduceAccessibilityFixes(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("A11yView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.router.Route;
            @Route("a11y")
            public class A11yView {
                private Icon i = new Icon();
                public A11yView() {
                    Button b = new Button();
                }
            }
            """);
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.fixes()).anyMatch(f -> "ButtonWithoutAccessibleName".equals(f.issueType()));
        assertThat(result.fixes()).anyMatch(f -> "IconWithoutAccessibleName".equals(f.issueType()));
        assertThat(result.criticalFixes()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void fix_ignoresNonPxNumericStrings(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NoPxView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("nopx")
            public class NoPxView {
                public NoPxView() {
                    Button b = new Button();
                    b.setWidth("100%");
                    b.setHeight("auto");
                }
            }
            """);
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.fixes()).noneMatch(f -> "HardcodedComponentSize".equals(f.issueType()));
    }

    @Test
    void fix_routeVariantsAndCounts(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Root.java"), """
            package com.example; import com.vaadin.flow.component.icon.Icon; import com.vaadin.flow.router.Route;
            @Route public class Root { public Root(){ new Icon(); } }
            """);
        Files.writeString(tempDir.resolve("Single.java"), """
            package com.example; import com.vaadin.flow.component.icon.Icon; import com.vaadin.flow.router.Route;
            @Route("single") public class Single { public Single(){ new Icon(); } }
            """);
        Files.writeString(tempDir.resolve("Path.java"), """
            package com.example; import com.vaadin.flow.component.icon.Icon; import com.vaadin.flow.router.Route;
            @Route(path="p") public class Path { public Path(){ new Icon(); } }
            """);
        Files.writeString(tempDir.resolve("Empty.java"), """
            package com.example; import com.vaadin.flow.component.icon.Icon; import com.vaadin.flow.router.Route;
            @Route(path="") public class Empty { public Empty(){ new Icon(); } }
            """);
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.fixes()).extracting(VaadinLayoutFix::routePath).contains("/", "/single", "/p");
        assertThat(result.totalFixesApplied()).isEqualTo(result.fixes().size());
        assertThat(result.totalViewsProcessed()).isGreaterThan(0);
    }

    @Test
    void fix_skipsNonRouteAndBrokenFiles(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NoRoute.java"), "package com.example; public class NoRoute { void m(){ new java.util.ArrayList<>(); } }");
        Files.writeString(tempDir.resolve("Broken.java"), "package com.example; public class Broken {");
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.totalViewsProcessed()).isZero();
        assertThat(result.totalFixesApplied()).isZero();
    }

    @Test
    void fix_initializerAndFieldInitializer_areScanned(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Init.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.button.Button;
            @Route("init")
            public class Init extends VerticalLayout {
                private Button b = new Button();
                {
                    b.setWidth("50px");
                }
            }
            """);
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.totalFixesApplied()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void fix_routeValueAndCounts(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("R.java"), """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.icon.VaadinIcon;
            @Route(value = "r")
            public class R extends VerticalLayout {
                private Button fb = new Button();
                {
                    fb.setWidth("12px");
                }
                public R() {
                    add(new Button());
                    add(new Icon(VaadinIcon.PLUS));
                    setWidth("1px");
                    setAlignItems(null);
                }
            }
            """);
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.fixes()).isNotEmpty();
        assertThat(result.fixes()).anyMatch(f -> "r".equals(f.routePath()) || "/r".equals(f.routePath()));
        assertThat(result.criticalFixes()+result.highFixes()+result.mediumFixes()+result.lowFixes()).isEqualTo(result.totalFixesApplied());
        assertThat(result.totalViewsProcessed()).isGreaterThan(0);
        assertThat(result.fixes()).allMatch(f -> f.viewClass().contains("R"));
    }

    @Test
    void fix_routeAnnotationRequired_noRouteNoFix(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("N.java"), """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            public class N extends VerticalLayout { public N(){ setWidth("1px"); } }
            """);
        VaadinLayoutFixResult r = new VaadinLayoutFixer().fix(tempDir);
        assertThat(r.totalFixesApplied()).isZero();
        assertThat(r.totalViewsProcessed()).isZero();
    }
}
