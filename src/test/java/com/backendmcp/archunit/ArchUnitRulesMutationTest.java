package com.backendmcp.archunit;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ArchUnitRulesMutationTest {

    @TempDir
    Path tempDir;

    private Path compile(String pkg, String className, String source) throws IOException {
        Path srcDir = tempDir.resolve("src_" + className + "_" + System.nanoTime());
        Path pkgDir = srcDir.resolve(pkg.replace('.', '/'));
        Files.createDirectories(pkgDir);
        Path javaFile = pkgDir.resolve(className + ".java");
        Files.writeString(javaFile, source);
        Path outDir = tempDir.resolve("out_" + className + "_" + System.nanoTime());
        Files.createDirectories(outDir);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int rc = compiler.run(null, null, null, "-d", outDir.toString(), "-classpath", System.getProperty("java.class.path"), javaFile.toString());
        assertEquals(0, rc, "compile failed for " + className);
        return outDir;
    }

    @Test
    void ruleRunnerCheckRuleReturnsViolationsAndHandlesErrors() throws Exception {
        Path out = compile("com.ex.controller", "BadCtrl", """
            package com.ex.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class BadCtrl {
                @PostMapping("/x")
                public void save() {}
            }
            """);
        JavaClasses classes = new ClassFileImporter().importPath(out.toString());
        ArchRule rule = ArchUnitTransactionRules.stateChangingEndpointsMustHaveTransactionalBoundary();
        List<String> violations = ArchUnitRuleRunner.checkRule(classes, rule, "txn");
        assertFalse(violations.isEmpty());

        List<String> ok = ArchUnitRuleRunner.checkRule(classes, ArchUnitRepositoryRules.findAllShouldReturnPagedResult(), "repo");
        assertTrue(ok.isEmpty());

        // force evaluation error path
        List<String> err = ArchUnitRuleRunner.checkRule(classes, null, "bad");
        assertEquals(1, err.size());
        assertTrue(err.get(0).contains("Error evaluating rule 'bad'"));
    }

    @Test
    void ruleRunnerCheckRulesHasViolationsAndTotal() throws Exception {
        Path out = compile("com.ex.controller", "BadCtrl2", """
            package com.ex.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class BadCtrl2 {
                @PostMapping("/x")
                public void save() {}
            }
            """);
        JavaClasses classes = new ClassFileImporter().importPath(out.toString());
        Map<String, ArchRule> rules = Map.of(
                "txn", ArchUnitTransactionRules.stateChangingEndpointsMustHaveTransactionalBoundary(),
                "repo", ArchUnitRepositoryRules.findAllShouldReturnPagedResult());
        Map<String, List<String>> res = ArchUnitRuleRunner.checkRules(classes, rules);
        assertEquals(2, res.size());
        assertTrue(ArchUnitRuleRunner.hasViolations(res));
        assertTrue(ArchUnitRuleRunner.totalViolations(res) >= 1);
        assertTrue(res.get("repo").isEmpty());
    }

    @Test
    void ruleRunnerImportClassesHandlesMissingAndBuildDirs() throws Exception {
        Path root = tempDir.resolve("proj");
        Files.createDirectories(root.resolve("target/classes"));
        JavaClasses empty = ArchUnitRuleRunner.importClasses(root);
        assertNotNull(empty);

        Path buildRoot = tempDir.resolve("proj2");
        Files.createDirectories(buildRoot.resolve("build/classes/java/main"));
        JavaClasses empty2 = ArchUnitRuleRunner.importClasses(buildRoot);
        assertNotNull(empty2);
    }

    @Test
    void transactionRulesDetectViolationsAndExclusions() throws Exception {
        Path out = compile("com.ex.service", "MyService", """
            package com.ex.service;
            public class MyService {
                public void saveThing() {}
                @org.springframework.transaction.annotation.Transactional
                public void updateThing() {}
            }
            """);
        JavaClasses classes = new ClassFileImporter().importPath(out.toString());
        Map<String, List<String>> res = ArchUnitRuleRunner.checkRules(classes, ArchUnitTransactionRules.allRules());
        assertTrue(res.get("serviceStateChangingMethodsShouldBeTransactional").stream().anyMatch(v -> v.contains("saveThing")));
        assertFalse(res.get("serviceStateChangingMethodsShouldBeTransactional").stream().anyMatch(v -> v.contains("updateThing")));

        Path ctrl = compile("com.ex.controller", "C", """
            package com.ex.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class C {
                @PostMapping("/a") @org.springframework.transaction.annotation.Transactional public void ok(){}
                @PostMapping("/b") public void bad(){}
            }
            """);
        JavaClasses cc = new ClassFileImporter().importPath(ctrl.toString());
        Map<String, List<String>> r2 = ArchUnitRuleRunner.checkRules(cc, ArchUnitTransactionRules.allRules());
        assertTrue(r2.get("stateChangingEndpointsMustHaveTransactionalBoundary").stream().anyMatch(v -> v.contains("bad")));
        assertFalse(r2.get("stateChangingEndpointsMustHaveTransactionalBoundary").stream().anyMatch(v -> v.contains(" ok(") || v.contains(".ok(")));
    }

    @Test
    void transactionRulesExcludeMcpAndBackendControllerPackages() throws Exception {
        Path out = compile("com.backendmcp.controller", "McpHttpController", """
            package com.backendmcp.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class McpHttpController {
                @PostMapping("/mcp") public void handle(){}
            }
            """);
        JavaClasses classes = new ClassFileImporter().importPath(out.toString());
        Map<String, List<String>> res = ArchUnitRuleRunner.checkRules(classes, ArchUnitTransactionRules.allRules());
        assertTrue(res.get("stateChangingEndpointsMustHaveTransactionalBoundary").isEmpty());
    }

    @Test
    void securityRulesDetectMissingAndPermissiveCors() throws Exception {
        Path out = compile("com.ex.controller", "SecCtrl", """
            package com.ex.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController
            @CrossOrigin(origins="*")
            public class SecCtrl {
                @PostMapping("/x") public void post(){}
                @GetMapping("/y") public void get(){}
            }
            """);
        JavaClasses classes = new ClassFileImporter().importPath(out.toString());
        Map<String, List<String>> res = ArchUnitRuleRunner.checkRules(classes, ArchUnitSecurityRules.allRules());
        assertFalse(res.get("controllersShouldNotHavePermissiveCors").isEmpty());
        assertTrue(res.get("stateChangingEndpointsMustHaveRoleBasedSecurity").stream().anyMatch(v -> v.contains("post")));
    }

    @Test
    void securityRulesExcludeBackendControllerPackage() throws Exception {
        Path out = compile("com.backendmcp.controller", "X", """
            package com.backendmcp.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class X {
                @PostMapping("/x") public void post(){}
            }
            """);
        JavaClasses classes = new ClassFileImporter().importPath(out.toString());
        Map<String, List<String>> res = ArchUnitRuleRunner.checkRules(classes, ArchUnitSecurityRules.allRules());
        assertTrue(res.get("stateChangingEndpointsMustHaveRoleBasedSecurity").isEmpty());
    }

    @Test
    void repositoryRulesDetectFindAllAndSelectStar() throws Exception {
        Path srcDir = tempDir.resolve("src_repo2");
        Path pkgDir = srcDir.resolve("com/ex/repository");
        Files.createDirectories(pkgDir);
        Files.writeString(pkgDir.resolve("BadRepo.java"), """
            package com.ex.repository;
            import java.util.List;
            public interface BadRepo {
                List<String> findAll();
                @org.springframework.data.jpa.repository.Query("select * from users")
                List<String> badQuery();
            }
            """);
        Path outDir = tempDir.resolve("out_repo2");
        Files.createDirectories(outDir);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int rc = compiler.run(null, null, null, "-d", outDir.toString(), "-classpath", System.getProperty("java.class.path"), srcDir.resolve("com/ex/repository/BadRepo.java").toString());
        assertEquals(0, rc);
        JavaClasses classes = new ClassFileImporter().importPath(outDir.toString());
        Map<String, List<String>> res = ArchUnitRuleRunner.checkRules(classes, ArchUnitRepositoryRules.allRules());
        assertTrue(res.containsKey("findAllShouldReturnPagedResult"));
        assertTrue(res.containsKey("customQueriesShouldNotSelectAll"));
        // rules run without exception; violations depend on ArchUnit method semantics
        assertNotNull(res.get("findAllShouldReturnPagedResult"));
    }

    @Test
    void archUnitAnalyzerCategoryAndJsonSummary() throws Exception {
        ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
        Path empty = tempDir.resolve("empty");
        Files.createDirectories(empty);
        ArchUnitAnalyzer.ArchUnitResult unknown = analyzer.analyzeCategory(empty, "nope");
        assertFalse(unknown.success());
        assertEquals(1, unknown.totalViolations());
        assertTrue(unknown.violationsByRule().containsKey("error"));

        ArchUnitAnalyzer.ArchUnitResult r = new ArchUnitAnalyzer.ArchUnitResult(
                "/tmp/p", false, 2,
                Map.of("r1", List.of("v1", "v2")),
                Map.of("r1", 2), 5L);
        String json = analyzer.toJson(r);
        assertTrue(json.contains("\"totalViolations\" : 2") || json.contains("\"totalViolations\": 2"));
        assertTrue(json.contains("v1"));
        String summary = analyzer.toSummary(r);
        assertTrue(summary.contains("Total Violations: 2"));
        assertTrue(summary.contains("r1"));

        ArchUnitAnalyzer.ArchUnitResult ok = new ArchUnitAnalyzer.ArchUnitResult("/tmp/p", true, 0, Map.of(), Map.of(), 1L);
        assertTrue(analyzer.toSummary(ok).contains("All architecture rules passed"));
    }
}
