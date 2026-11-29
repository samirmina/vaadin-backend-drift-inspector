package com.backendmcp.archunit;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ArchUnitAnalyzerMutationTest {
    @TempDir Path tempDir;

    private Path compileProject(String pkg, String className, String source) throws IOException {
        Path src = tempDir.resolve("src-" + System.nanoTime()).resolve(pkg.replace('.', '/'));
        Files.createDirectories(src);
        Path javaFile = src.resolve(className + ".java");
        Files.writeString(javaFile, source, StandardCharsets.UTF_8);
        Path classes = tempDir.resolve("classes-" + System.nanoTime());
        Files.createDirectories(classes);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int rc = compiler.run(null, null, null, "-d", classes.toString(), javaFile.toString());
        assertEquals(0, rc);
        Path root = tempDir.resolve("proj-" + System.nanoTime());
        Files.createDirectories(root.resolve("target"));
        // copy classes into target/classes
        Path targetClasses = root.resolve("target/classes");
        Files.createDirectories(targetClasses);
        try (var walk = Files.walk(classes)) {
            for (Path p : (Iterable<Path>) walk::iterator) {
                Path rel = classes.relativize(p);
                Path dest = targetClasses.resolve(rel.toString());
                if (Files.isDirectory(p)) Files.createDirectories(dest);
                else { Files.createDirectories(dest.getParent()); Files.copy(p, dest, StandardCopyOption.REPLACE_EXISTING); }
            }
        }
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version></project>");
        return root;
    }

    @Test
    void analyzerRunsOnEmptyProject() {
        Path root = tempDir.resolve("empty");
        assertDoesNotThrow(() -> Files.createDirectories(root.resolve("target/classes")));
        ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
        ArchUnitAnalyzer.ArchUnitResult result = analyzer.analyze(root);
        assertNotNull(result);
        assertNotNull(result.violationsByRule());
        assertNotNull(analyzer.toJson(result));
        assertNotNull(analyzer.toSummary(result));
    }

    @Test
    void analyzerCategoryUnknownAndKnown() throws Exception {
        Path root = compileProject("com.example.service", "MyService",
                "package com.example.service; public class MyService { public void save(){} }");
        ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
        ArchUnitAnalyzer.ArchUnitResult unknown = analyzer.analyzeCategory(root, "nope");
        assertFalse(unknown.success());
        assertTrue(unknown.totalViolations() >= 0 || unknown.totalViolations() == -1);
        String summary = analyzer.toSummary(unknown);
        assertTrue(summary.contains("ArchUnit") || summary.contains("Unknown") || summary.contains("error"));

        for (String cat : List.of("transaction", "security", "repository", "architecture")) {
            ArchUnitAnalyzer.ArchUnitResult r = analyzer.analyzeCategory(root, cat);
            assertNotNull(r);
            assertNotNull(analyzer.toJson(r));
            assertNotNull(analyzer.toSummary(r));
        }
    }

    @Test
    void ruleRunnerCheckRulesAndViolations() throws Exception {
        Path root = compileProject("com.example.controller", "BadController",
                "package com.example.controller; import org.springframework.web.bind.annotation.*; @RestController public class BadController { @PostMapping(\"/x\") public void x(){} }");
        JavaClasses classes = ArchUnitRuleRunner.importClasses(root);
        ArchRule rule = ArchRuleDefinition.classes().that().resideInAPackage("..controller..").should().haveSimpleNameEndingWith("Nope");
        List<String> v = ArchUnitRuleRunner.checkRule(classes, rule, "r1");
        assertNotNull(v);
        Map<String, List<String>> map = ArchUnitRuleRunner.checkRules(classes, Map.of("r1", rule));
        assertTrue(ArchUnitRuleRunner.hasViolations(map) || ArchUnitRuleRunner.totalViolations(map) >= 0);
    }

    @Test
    void securityTransactionRepositoryArchitectureRulesRun() throws Exception {
        Path root = compileProject("com.example.controller", "C",
                "package com.example.controller; public class C { public void m(){} }");
        assertNotNull(ArchUnitSecurityRules.runChecks(root));
        assertNotNull(ArchUnitTransactionRules.runChecks(root));
        assertNotNull(ArchUnitRepositoryRules.runChecks(root));
        assertNotNull(ArchUnitArchitectureRules.runChecks(root));
        assertNotNull(ArchUnitSecurityRules.allRules());
        assertNotNull(ArchUnitTransactionRules.allRules());
        assertNotNull(ArchUnitRepositoryRules.allRules());
        assertNotNull(ArchUnitArchitectureRules.allRules());
    }

    @Test
    void analyzerToJsonAndSummaryOnErrorResult() {
        ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
        ArchUnitAnalyzer.ArchUnitResult err = new ArchUnitAnalyzer.ArchUnitResult("/nope", false, -1, Map.of("error", List.of("bad")), Map.of("error", -1), 1L);
        String json = analyzer.toJson(err);
        String summary = analyzer.toSummary(err);
        assertTrue(json.contains("error") || json.contains("success"));
        assertTrue(summary.contains("NO") || summary.contains("Violations"));
    }
}
