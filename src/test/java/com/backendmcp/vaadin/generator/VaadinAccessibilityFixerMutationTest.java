package com.backendmcp.vaadin.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinAccessibilityFixerMutationTest {

    @Test
    void generate_fixesRouteViewsAndWritesOutput(@TempDir Path tempDir) throws Exception {
        Path src = tempDir.resolve("src");
        Path out = tempDir.resolve("out");
        Files.createDirectories(src);
        Files.writeString(src.resolve("MyView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.router.Route;
            @Route("my")
            public class MyView {
                private Icon icon = new Icon();
                public MyView() {
                    Button b = new Button();
                    b.setText("Save");
                }
            }
            """);

        VaadinAccessibilityFixer.GenerationResult result = VaadinAccessibilityFixer.generate(src, out);
        assertThat(result).isNotNull();
        assertThat(result.success).isTrue();
        assertThat(result.errors).isEmpty();
        assertThat(result.generatedFiles).isNotEmpty();
        Path generated = Path.of(result.generatedFiles.get(0));
        assertThat(Files.exists(generated)).isTrue();
        String content = Files.readString(generated);
        assertThat(content).contains("Button").contains("Route");
        assertThat(content).contains("new Button(\"Action\")");
    }

    @Test
    void generate_skipsNonRouteAndHandlesBroken(@TempDir Path tempDir) throws Exception {
        Path src = tempDir.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("NoRoute.java"), "package com.example; public class NoRoute { }");
        Files.writeString(src.resolve("Broken.java"), "package com.example; public class Broken {");
        VaadinAccessibilityFixer.GenerationResult result = VaadinAccessibilityFixer.generate(src, tempDir.resolve("out"));
        assertThat(result).isNotNull();
        assertThat(result.generatedFiles).isEmpty();
    }

    @Test
    void generate_handlesNullOutputDir(@TempDir Path tempDir) throws Exception {
        Path src = tempDir.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Plain.java"), "package com.example; import com.vaadin.flow.router.Route; @Route public class Plain { }");
        VaadinAccessibilityFixer.GenerationResult result = VaadinAccessibilityFixer.generate(src, null);
        assertThat(result).isNotNull();
    }
}
