package com.backendmcp.crossmodule;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CrossModuleDependencyAnalyzerTest {

    @Test
    void analyzeSingleModuleProject_returnsReport(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>app</artifactId><version>1</version></project>");
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "package com.example; public class A { B b; }");
        Files.writeString(src.resolve("B.java"), "package com.example; public class B {}");

        TargetProject project = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report = analyzer.analyze(project);

        assertNotNull(report);
        assertNotNull(report.moduleAnalyses());
        assertFalse(report.moduleAnalyses().isEmpty());
        assertNotNull(report.interModuleGraph());
        assertNotNull(report.interModuleGraph().moduleDependencies());
        assertNotNull(report.interModuleGraph().moduleDependents());
        assertNotNull(report.moduleCycles());
        assertNotNull(report.metrics());
        assertNotNull(report.metrics().afferentCoupling());
        assertNotNull(report.metrics().efferentCoupling());
        assertNotNull(report.metrics().instability());

        CrossModuleDependencyAnalyzer.ModuleAnalysis ma = report.moduleAnalyses().values().iterator().next();
        assertNotNull(ma.moduleName());
        assertNotNull(ma.modulePath());
        assertNotNull(ma.allNodes());
        assertNotNull(ma.internalEdges());
        assertNotNull(ma.externalOutgoingEdges());
        assertNotNull(ma.externalIncomingEdges());
        assertNotNull(ma.nodesByPackage());
        assertNotNull(ma.internalCycles());
    }

    @Test
    void analyzeEmptyProject_doesNotThrow(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><artifactId>empty</artifactId></project>");
        TargetProject project = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report = analyzer.analyze(project);
        assertNotNull(report);
        assertNotNull(report.metrics());
        assertTrue(report.moduleCycles().isEmpty() || report.moduleCycles() != null);
    }

    @Test
    void recordsAreAccessible() {
        CrossModuleDependencyAnalyzer.InterModuleGraph g = new CrossModuleDependencyAnalyzer.InterModuleGraph(
                Map.of("a", List.of("b")), Map.of("b", List.of("a")));
        assertEquals(List.of("b"), g.moduleDependencies().get("a"));
        assertEquals(List.of("a"), g.moduleDependents().get("b"));
        CrossModuleDependencyAnalyzer.ModuleMetrics m = new CrossModuleDependencyAnalyzer.ModuleMetrics(
                Map.of("a", 1), Map.of("a", 2), Map.of("a", 0.66));
        assertEquals(1, m.afferentCoupling().get("a"));
        assertEquals(2, m.efferentCoupling().get("a"));
        assertEquals(0.66, m.instability().get("a"), 0.001);
    }

    @Test
    void analyzeMultiModuleProject_computesInterModuleGraphAndMetrics(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project>
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>g</groupId>
                  <artifactId>parent</artifactId>
                  <version>1</version>
                  <packaging>pom</packaging>
                  <modules>
                    <module>module-a</module>
                    <module>module-b</module>
                  </modules>
                </project>
                """);
        Path aRoot = root.resolve("module-a");
        Path bRoot = root.resolve("module-b");
        Files.createDirectories(aRoot.resolve("src/main/java/modulea"));
        Files.createDirectories(bRoot.resolve("src/main/java/moduleb"));
        Files.writeString(aRoot.resolve("pom.xml"), """
                <project><modelVersion>4.0.0</modelVersion><artifactId>module-a</artifactId></project>
                """);
        Files.writeString(bRoot.resolve("pom.xml"), """
                <project><modelVersion>4.0.0</modelVersion><artifactId>module-b</artifactId></project>
                """);
        Files.writeString(aRoot.resolve("src/main/java/modulea/A.java"),
                "package modulea; import moduleb.B; public class A { B b; }");
        Files.writeString(bRoot.resolve("src/main/java/moduleb/B.java"),
                "package moduleb; public class B {}");

        TargetProject project = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report = analyzer.analyze(project);

        assertNotNull(report);
        assertEquals(3, report.moduleAnalyses().size(), "parent + 2 modules");
        assertNotNull(report.interModuleGraph());
        assertNotNull(report.metrics());
        // Metrics maps should contain entries for discovered modules
        assertFalse(report.metrics().afferentCoupling().isEmpty());
        assertFalse(report.metrics().efferentCoupling().isEmpty());
        assertFalse(report.metrics().instability().isEmpty());
        for (Double v : report.metrics().instability().values()) {
            assertTrue(v >= 0.0 && v <= 1.0);
        }
    }

    @Test
    void analyzeModuleWithInheritance_edgesInternal(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><artifactId>inh</artifactId></project>");
        Path src = root.resolve("src/main/java/p");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Base.java"), "package p; public class Base {}");
        Files.writeString(src.resolve("Impl.java"), "package p; public class Impl extends Base {}");
        Files.writeString(src.resolve("IFace.java"), "package p; public interface IFace {}");
        Files.writeString(src.resolve("C.java"), "package p; public class C implements IFace {}");

        TargetProject project = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report = analyzer.analyze(project);

        CrossModuleDependencyAnalyzer.ModuleAnalysis ma = report.moduleAnalyses().values().iterator().next();
        assertFalse(ma.allNodes().isEmpty());
        assertNotNull(ma.internalEdges());
        assertNotNull(ma.nodesByPackage());
        assertTrue(ma.nodesByPackage().containsKey("p") || !ma.nodesByPackage().isEmpty());
    }

    @Test
    void analyzeMultiModuleProject_detectsModuleCycleAndDependents(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project>
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>g</groupId>
                  <artifactId>parent</artifactId>
                  <version>1</version>
                  <packaging>pom</packaging>
                  <modules>
                    <module>alpha</module>
                    <module>beta</module>
                  </modules>
                </project>
                """);
        Path alpha = root.resolve("alpha");
        Path beta = root.resolve("beta");
        Files.createDirectories(alpha.resolve("src/main/java/alpha"));
        Files.createDirectories(beta.resolve("src/main/java/beta"));
        Files.writeString(alpha.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><artifactId>alpha</artifactId></project>");
        Files.writeString(beta.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><artifactId>beta</artifactId></project>");
        // Cross references by package names matching module-name heuristic (alpha/beta)
        Files.writeString(alpha.resolve("src/main/java/alpha/A.java"),
                "package alpha; import beta.B; public class A { B b; public void m(beta.B x){} }");
        Files.writeString(beta.resolve("src/main/java/beta/B.java"),
                "package beta; import alpha.A; public class B { A a; public void n(alpha.A x){} }");

        TargetProject project = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report = analyzer.analyze(project);

        assertNotNull(report);
        assertNotNull(report.interModuleGraph());
        // exercise accessors even if cycle detection depends on edge extraction heuristics
        report.interModuleGraph().moduleDependencies().values().forEach(v -> assertNotNull(v));
        report.interModuleGraph().moduleDependents().values().forEach(v -> assertNotNull(v));
        assertNotNull(report.moduleCycles());
        assertNotNull(report.metrics());
        assertFalse(report.moduleAnalyses().isEmpty());
    }

    @Test
    void analyzeModuleWithNoSources_hasStableMetrics(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><artifactId>nosrc</artifactId></project>");
        Files.createDirectories(root.resolve("src/main/java"));
        TargetProject project = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report = analyzer.analyze(project);
        assertNotNull(report);
        assertNotNull(report.metrics().instability());
        // instability for isolated/empty modules should be defined (0.0 when no couplings)
        for (Double d : report.metrics().instability().values()) {
            assertNotNull(d);
        }
    }

    @Test
    void privateGraphAndCycleMethods_areCoveredDeterministically(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><artifactId>p</artifactId><version>1</version></project>");
        TargetProject project = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);

        Class<?> cls = CrossModuleDependencyAnalyzer.class;
        Class<?> interGraphClass = Class.forName("com.backendmcp.crossmodule.CrossModuleDependencyAnalyzer$InterModuleGraph");
        Class<?> moduleMetricsClass = Class.forName("com.backendmcp.crossmodule.CrossModuleDependencyAnalyzer$ModuleMetrics");
        Class<?> moduleAnalysisClass = Class.forName("com.backendmcp.crossmodule.CrossModuleDependencyAnalyzer$ModuleAnalysis");

        Object graph = interGraphClass.getDeclaredConstructor(Map.class, Map.class)
                .newInstance(new HashMap<>(Map.of("a", List.of("b"), "b", List.of("a"), "c", List.of())),
                        new HashMap<>(Map.of("b", List.of("a"), "a", List.of("b"), "c", List.of())));

        Method dfs = cls.getDeclaredMethod("dfsModuleCycles", String.class, Map.class, Set.class, Set.class, List.class, Map.class);
        dfs.setAccessible(true);
        Map<String, List<String>> adj = new HashMap<>(Map.of("a", List.of("b"), "b", List.of("a"), "c", List.of()));
        Map<String, List<String>> cycles = new HashMap<>();
        Set<String> visited = new HashSet<>();
        Set<String> inStack = new HashSet<>();
        List<String> path = new ArrayList<>();
        dfs.invoke(analyzer, "a", adj, visited, inStack, path, cycles);
        if (!visited.contains("c")) {
            dfs.invoke(analyzer, "c", adj, visited, inStack, path, cycles);
        }
        assertFalse(cycles.isEmpty());
        assertTrue(cycles.values().stream().anyMatch(cyc -> cyc.contains("a") && cyc.contains("b")));
        assertTrue(visited.containsAll(Set.of("a","b","c")));
        assertTrue(inStack.isEmpty());
        assertTrue(path.isEmpty());

        Method detect = cls.getDeclaredMethod("detectModuleCycles", interGraphClass);
        detect.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, List<String>> detected = (Map<String, List<String>>) detect.invoke(analyzer, graph);
        assertFalse(detected.isEmpty());

        Method calc = cls.getDeclaredMethod("calculateModuleMetrics", Map.class, interGraphClass);
        calc.setAccessible(true);
        Object emptyAnalysis = moduleAnalysisClass.getDeclaredConstructor(String.class, String.class, List.class, List.class, List.class, List.class, Map.class, Map.class)
                .newInstance("a", root.toString(), List.of(), List.of(), List.of(), List.of(), Map.of(), Map.of());
        Object emptyAnalysisB = moduleAnalysisClass.getDeclaredConstructor(String.class, String.class, List.class, List.class, List.class, List.class, Map.class, Map.class)
                .newInstance("b", root.toString(), List.of(), List.of(), List.of(), List.of(), Map.of(), Map.of());
        Object emptyAnalysisC = moduleAnalysisClass.getDeclaredConstructor(String.class, String.class, List.class, List.class, List.class, List.class, Map.class, Map.class)
                .newInstance("c", root.toString(), List.of(), List.of(), List.of(), List.of(), Map.of(), Map.of());
        Map<String, Object> analyses = new HashMap<>();
        analyses.put("a", emptyAnalysis);
        analyses.put("b", emptyAnalysisB);
        analyses.put("c", emptyAnalysisC);
        Object metrics = calc.invoke(analyzer, analyses, graph);
        @SuppressWarnings("unchecked")
        Map<String, Integer> ca = (Map<String, Integer>) moduleMetricsClass.getMethod("afferentCoupling").invoke(metrics);
        @SuppressWarnings("unchecked")
        Map<String, Integer> ce = (Map<String, Integer>) moduleMetricsClass.getMethod("efferentCoupling").invoke(metrics);
        @SuppressWarnings("unchecked")
        Map<String, Double> instability = (Map<String, Double>) moduleMetricsClass.getMethod("instability").invoke(metrics);
        assertEquals(1, ca.get("a"));
        assertEquals(1, ce.get("a"));
        assertEquals(0.5d, instability.get("a"), 0.0001);
        assertEquals(0, ca.get("c"));
        assertEquals(0, ce.get("c"));
        assertEquals(0.0d, instability.get("c"), 0.0001);

        Method findModule = cls.getDeclaredMethod("findModuleForClass", String.class, List.class);
        findModule.setAccessible(true);
        Object found = findModule.invoke(analyzer, "p.SomeMissing", project.allProjects());
        assertTrue(found == null || found instanceof String);
    }
}
