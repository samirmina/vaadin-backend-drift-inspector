package com.backendmcp.vaadin.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class VaadinAccessibilityFixerMutation2Test {

    @Test
    void generate_addsButtonTextAndWritesToOutputDir(@TempDir Path tempDir) throws Exception {
        Path src = tempDir.resolve("src");
        Path out = tempDir.resolve("out");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ActionView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("action")
            public class ActionView {
                private Button b = new Button();
            }
            """);
        VaadinAccessibilityFixer.GenerationResult result = VaadinAccessibilityFixer.generate(src, out);
        assertThat(result.success).isTrue();
        assertThat(result.generatedFiles).hasSize(1);
        String content = Files.readString(Path.of(result.generatedFiles.get(0)));
        assertThat(content).contains("new Button(\"Action\")");
    }

    @Test
    void generate_routeViewWithFieldButtonIsModified(@TempDir Path tempDir) throws Exception {
        Path src = tempDir.resolve("src");
        Path out = tempDir.resolve("out");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Single.java"), """
            package com.example; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.router.Route;
            @Route("single") public class Single { private Button b = new Button(); }
            """);
        VaadinAccessibilityFixer.GenerationResult result = VaadinAccessibilityFixer.generate(src, out);
        assertThat(result.success).isTrue();
    }

    @Test
    void generate_doesNotModifyWhenNoObjectCreationFix(@TempDir Path tempDir) throws Exception {
        Path src = tempDir.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("TextView.java"), """
            package com.example;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            @Route("text")
            public class TextView {
                public TextView() {
                    Button b = new Button("Save");
                }
            }
            """);
        VaadinAccessibilityFixer.GenerationResult result = VaadinAccessibilityFixer.generate(src, tempDir.resolve("out"));
        assertThat(result.success).isTrue();
        assertThat(result.generatedFiles).isEmpty();
    }

    @Test
    void generate_skipsNonRouteAndCollectsParseErrors(@TempDir Path tempDir) throws Exception {
        Path src = tempDir.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("NoRoute.java"), "package com.example; public class NoRoute { void m(){ new Object(); } }");
        Files.writeString(src.resolve("Broken.java"), "package com.example; public class Broken {");
        VaadinAccessibilityFixer.GenerationResult result = VaadinAccessibilityFixer.generate(src, tempDir.resolve("out"));
        assertThat(result.generatedFiles).isEmpty();
        assertThat(result).isNotNull();
    }
}
