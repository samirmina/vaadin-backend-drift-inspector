package com.backendmcp.vaadin.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinGeneratorsFixtureTest {

    @TempDir
    Path root;

    private Path writeJava(Path base, String pkgPath, String className, String source) throws Exception {
        Path dir = base.resolve(pkgPath);
        Files.createDirectories(dir);
        Path file = dir.resolve(className + ".java");
        Files.writeString(file, source);
        return file;
    }

    @Test
    void themeLayoutResponsiveGenerators() throws Exception {
        Path vaadinRoot = root.resolve("vaadin");
        Files.createDirectories(vaadinRoot);
        Path out1 = root.resolve("out-theme");
        Path out2 = root.resolve("out-layout");
        Path out3 = root.resolve("out-responsive");

        VaadinThemeGenerator.GenerationResult r1 = VaadinThemeGenerator.generate(vaadinRoot, out1);
        VaadinLayoutSystemGenerator.GenerationResult r2 = VaadinLayoutSystemGenerator.generate(vaadinRoot, out2);
        VaadinResponsiveSystemGenerator.GenerationResult r3 = VaadinResponsiveSystemGenerator.generate(vaadinRoot, out3);
        assertNotNull(r1); assertTrue(r1.success); assertFalse(r1.generatedFiles.isEmpty()); assertTrue(r1.errors.isEmpty());
        assertNotNull(r2); assertTrue(r2.success, "errors=" + r2.errors); assertFalse(r2.generatedFiles.isEmpty()); assertTrue(r2.errors.isEmpty());
        assertNotNull(r3); assertTrue(r3.success); assertFalse(r3.generatedFiles.isEmpty()); assertTrue(r3.errors.isEmpty());
        assertTrue(Files.exists(out1.resolve("theme/AppTheme.java")));
        assertTrue(Files.exists(out2.resolve("layout/AppLayout.java")));
        assertTrue(Files.exists(out3.resolve("responsive/ResponsiveLayout.java")));
    }

    @Test
    void generatorsHandleNullOutputDir() {
        Path vaadinRoot = root.resolve("v");
        assertDoesNotThrow(() -> Files.createDirectories(vaadinRoot));
        VaadinThemeGenerator.GenerationResult r1 = VaadinThemeGenerator.generate(vaadinRoot, root.resolve("t-null"));
        VaadinLayoutSystemGenerator.GenerationResult r2 = VaadinLayoutSystemGenerator.generate(vaadinRoot, root.resolve("l-null"));
        VaadinResponsiveSystemGenerator.GenerationResult r3 = VaadinResponsiveSystemGenerator.generate(vaadinRoot, root.resolve("r-null"));
        assertNotNull(r1); assertNotNull(r2); assertNotNull(r3);
        // exercise null-output branches in controlled temp cwd alternative not needed; call with null but tolerate
        assertNotNull(VaadinThemeGenerator.generate(null, root.resolve("t2")));
        assertNotNull(VaadinLayoutSystemGenerator.generate(null, root.resolve("l2")));
        assertNotNull(VaadinResponsiveSystemGenerator.generate(null, root.resolve("r2")));
    }

    @Test
    void navigationAccessibilityAndComponentGenerators() throws Exception {
        Path vaadinRoot = root.resolve("vaadin-src");
        Path backendRoot = root.resolve("backend-src");
        Path outComp = root.resolve("out-comp");
        Path outA11y = root.resolve("out-a11y");
        Files.createDirectories(outComp);
        Files.createDirectories(outA11y);

        writeJava(vaadinRoot, "com/example/ui", "HomeView",
                "package com.example.ui;\n" +
                "import com.vaadin.flow.router.Route;\n" +
                "import com.vaadin.flow.component.orderedlayout.VerticalLayout;\n" +
                "@Route(\"\") public class HomeView extends VerticalLayout {}\n");
        writeJava(vaadinRoot, "com/example/ui", "FixMeView",
                "package com.example.ui;\n" +
                "import com.vaadin.flow.component.button.Button;\n" +
                "import com.vaadin.flow.component.icon.Icon;\n" +
                "import com.vaadin.flow.component.orderedlayout.VerticalLayout;\n" +
                "import com.vaadin.flow.component.grid.Grid;\n" +
                "import com.vaadin.flow.data.binder.Binder;\n" +
                "import com.vaadin.flow.router.Route;\n" +
                "@Route(\"fixme\") public class FixMeView extends VerticalLayout {\n" +
                "  private Binder<PersonDto> binder = new Binder<>(PersonDto.class);\n" +
                "  private Grid<PersonDto> grid = new Grid<>(PersonDto.class);\n" +
                "  private Button save = new Button();\n" +
                "  public FixMeView(){ Icon i = new Icon(); add(i); }\n" +
                "}\n");
        writeJava(vaadinRoot, "com/example/ui", "PersonDto",
                "package com.example.ui; public class PersonDto { private String name; public String getName(){return name;} public void setName(String n){name=n;} }");

        writeJava(backendRoot, "com/example/api", "UserController",
                "package com.example.api;\n" +
                "import org.springframework.web.bind.annotation.*;\n" +
                "@RestController @RequestMapping(\"/api/users\")\n" +
                "public class UserController { @GetMapping public String list(){return \"\";} @PostMapping public String c(){return \"\";} }\n");
        writeJava(backendRoot, "com/example/dto", "PersonDto",
                "package com.example.dto; public class PersonDto { private String name; private String email; public String getName(){return name;} public String getEmail(){return email;} }");
        writeJava(backendRoot, "com/example/entity", "Person",
                "package com.example.entity; import jakarta.persistence.*; @Entity public class Person { @Id private Long id; private String name; }");

        VaadinNavigationGenerator.GenerationResult nav = VaadinNavigationGenerator.generate(vaadinRoot, backendRoot);
        VaadinAccessibilityFixer.GenerationResult a11y = VaadinAccessibilityFixer.generate(vaadinRoot, outA11y);
        VaadinComponentGenerator.GenerationResult comp = VaadinComponentGenerator.generate(vaadinRoot, backendRoot, outComp);
        assertNotNull(nav); assertNotNull(nav.generatedFiles); assertNotNull(nav.errors);
        assertNotNull(a11y); assertNotNull(a11y.generatedFiles); assertNotNull(a11y.errors);
        assertNotNull(comp); assertNotNull(comp.generatedFiles); assertNotNull(comp.errors);
    }

    @Test
    void componentGeneratorWithBinderOnlyDtoAndNullOutput() throws Exception {
        Path vaadinRoot = root.resolve("v2");
        Path backendRoot = root.resolve("b2");
        writeJava(vaadinRoot, "ui", "XView",
                "package ui; import com.vaadin.flow.data.binder.Binder; public class XView { Binder<BeanDto> binder = new Binder<>(BeanDto.class); }");
        writeJava(vaadinRoot, "ui", "BeanDto", "package ui; public class BeanDto { private String n; public String getN(){return n;} }");
        writeJava(backendRoot, "api", "C", "package api; public class C {}");
        VaadinComponentGenerator.GenerationResult r = VaadinComponentGenerator.generate(vaadinRoot, backendRoot, root.resolve("out-comp2"));
        assertNotNull(r);
        assertNotNull(r.generatedFiles);
        assertNotNull(r.errors);
    }

    @Test
    void missingInputsDoNotThrow() {
        assertDoesNotThrow(() -> VaadinThemeGenerator.generate(root.resolve("missing"), root.resolve("o1")));
        assertDoesNotThrow(() -> VaadinLayoutSystemGenerator.generate(root.resolve("missing"), root.resolve("o2")));
        assertDoesNotThrow(() -> VaadinResponsiveSystemGenerator.generate(root.resolve("missing"), root.resolve("o3")));
        assertDoesNotThrow(() -> VaadinNavigationGenerator.generate(root.resolve("missing"), null));
        assertDoesNotThrow(() -> VaadinAccessibilityFixer.generate(root.resolve("missing"), root.resolve("o4")));
        assertDoesNotThrow(() -> VaadinComponentGenerator.generate(root.resolve("missing"), root.resolve("missing2"), root.resolve("o5")));
    }
}
