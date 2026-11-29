package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinLayoutFixerMutationTest {

    @Test
    void fix_generatesFixesAndSummary(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("FixView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("fix")
            public class FixView {
                private Icon i = new Icon();
                public FixView() {
                    VerticalLayout layout = new VerticalLayout();
                    layout.setWidth("100px");
                    layout.setHeight("50px");
                    layout.add(new Button());
                }
            }
            """);

        VaadinLayoutFixer fixer = new VaadinLayoutFixer();
        VaadinLayoutFixResult result = fixer.fix(tempDir);

        assertThat(result.totalViewsProcessed()).isGreaterThan(0);
        assertThat(result.totalFixesApplied()).isGreaterThan(0);
        assertThat(result.fixes()).extracting(VaadinLayoutFix::issueType)
            .contains("HardcodedComponentSize", "ButtonWithoutAccessibleName", "IconWithoutAccessibleName");
        assertThat(result.totalFixesApplied()).isEqualTo(result.fixes().size());
    }

    @Test
    void fix_skipsNonRouteAndBroken(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NoRoute.java"), "package com.example; public class NoRoute { void m(){} }");
        Files.writeString(tempDir.resolve("Broken.java"), "package com.example; public class Broken {");
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.totalViewsProcessed()).isZero();
        assertThat(result.totalFixesApplied()).isZero();
        assertThat(result.toSummary()).contains("No fixes needed");
    }

    @Test
    void fix_routeVariantsAndCounts(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Root.java"), """
            package com.example; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.router.Route;
            @Route public class Root { public Root(){ new Button(); } }
            """);
        Files.writeString(tempDir.resolve("Path.java"), """
            package com.example; import com.vaadin.flow.component.icon.Icon; import com.vaadin.flow.router.Route;
            @Route(path="p") public class Path { public Path(){ new Icon(); } }
            """);
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(tempDir);
        assertThat(result.fixes()).extracting(VaadinLayoutFix::routePath).contains("/", "/p");
        assertThat(result.totalFixesApplied()).isEqualTo(result.fixes().size());
    }
}
