package com.backendmcp.agent;

import com.backendmcp.model.DriftReport;
import com.backendmcp.platform.TargetProject;
import com.backendmcp.security.SecurityIntentReport;
import com.backendmcp.spring.SpringBeanAnalyzer;
import com.backendmcp.spring.SpringConfigValidator;
import com.backendmcp.vaadin.VaadinModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ParallelModuleAnalyzerTest {

    @Test
    void constructorsModulePairCreateAndShutdown(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>x</artifactId></project>");
        ParallelModuleAnalyzer a1 = new ParallelModuleAnalyzer(root);
        ParallelModuleAnalyzer a2 = new ParallelModuleAnalyzer(root, 2);
        assertNotNull(a1);
        assertNotNull(a2);
        ParallelModuleAnalyzer.ModulePair pair = new ParallelModuleAnalyzer.ModulePair("backend", "vaadin");
        assertEquals("backend", pair.backendModule());
        assertEquals("vaadin", pair.vaadinModule());

        ParallelModuleAnalyzer created = ParallelModuleAnalyzer.create(root);
        assertNotNull(created);
        created.shutdown();

        Path noProject = root.resolve("empty");
        Files.createDirectories(noProject);
        assertThrows(IllegalArgumentException.class, () -> ParallelModuleAnalyzer.create(noProject));

        a1.shutdown();
        a2.shutdown();
    }

    @Test
    void analyzeParallelMethodsOnSingleModuleProject(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>app</artifactId></project>");
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("App.java"), "package com.example; public class App {}");
        Files.writeString(src.resolve("MainView.java"),
                "package com.example;\n" +
                "import com.vaadin.flow.router.Route;\n" +
                "import com.vaadin.flow.component.orderedlayout.VerticalLayout;\n" +
                "@Route(\"\") public class MainView extends VerticalLayout {}\n");

        TargetProject project = TargetProject.discover(root).orElseThrow();
        ParallelModuleAnalyzer analyzer = new ParallelModuleAnalyzer(root, 2);
        try {
            Map<TargetProject, SpringBeanAnalyzer.SpringBeanAnalysis> beans = analyzer.analyzeBeansParallel(project);
            assertNotNull(beans);
            assertFalse(beans.isEmpty());

            Map<TargetProject, SpringConfigValidator.ConfigValidationResult> cfg = analyzer.analyzeConfigParallel(project, "default");
            assertNotNull(cfg);
            assertFalse(cfg.isEmpty());

            Map<TargetProject, VaadinModel> vaadin = analyzer.analyzeVaadinParallel(project);
            assertNotNull(vaadin);
            assertFalse(vaadin.isEmpty());

            Map<TargetProject, SecurityIntentReport> sec = analyzer.analyzeSecurityParallel(project);
            assertNotNull(sec);
            assertFalse(sec.isEmpty());

            Map<TargetProject, ?> caps = analyzer.analyzeCapabilityMapParallel(project);
            assertNotNull(caps);
            assertFalse(caps.isEmpty());

            ParallelModuleAnalyzer.ModulePair badPair = new ParallelModuleAnalyzer.ModulePair("missing-backend", "missing-vaadin");
            RuntimeException ex = assertThrows(RuntimeException.class, () -> analyzer.analyzeDriftParallel(project, List.of(badPair)));
            assertNotNull(ex);
        } finally {
            analyzer.shutdown();
        }
    }

    @Test
    void runParallelHelperViaReflection(@TempDir Path root) throws Exception {
        ParallelModuleAnalyzer analyzer = new ParallelModuleAnalyzer(root, 1);
        try {
            Method m = ParallelModuleAnalyzer.class.getDeclaredMethod("runParallel", List.class, java.util.function.Function.class);
            m.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<String, Integer> result = (Map<String, Integer>) m.invoke(analyzer, List.of("a", "bb"), (java.util.function.Function<String, Integer>) String::length);
            assertEquals(1, result.get("a"));
            assertEquals(2, result.get("bb"));

            @SuppressWarnings("unchecked")
            RuntimeException ex = assertThrows(RuntimeException.class, () -> {
                try {
                    m.invoke(analyzer, List.of("x"), (java.util.function.Function<String, Integer>) s -> { throw new IllegalStateException("boom"); });
                } catch (Exception e) {
                    if (e.getCause() instanceof RuntimeException re) throw re;
                    throw new RuntimeException(e);
                }
            });
            assertNotNull(ex);
        } finally {
            analyzer.shutdown();
        }
    }
}
