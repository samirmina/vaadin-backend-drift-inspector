package com.backendmcp.performance;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.expr.MethodCallExpr;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PerformanceAnalyzerTest {

    @Test
    void analyzeEmptyProject(@TempDir Path root) {
        PerformanceAnalyzer analyzer = new PerformanceAnalyzer(root);
        PerformanceProfile profile = analyzer.analyze(root);
        assertNotNull(profile);
        assertTrue(profile.issues().isEmpty());
        assertEquals(0, profile.totalClasses());
        assertEquals(0, profile.totalMethods());
        assertEquals(0, profile.totalIssues());
        assertEquals(0, profile.criticalIssues());
        assertEquals(0, profile.highIssues());
        assertEquals(0, profile.mediumIssues());
        assertEquals(0, profile.lowIssues());
        assertFalse(profile.hasIssues());
        assertTrue(profile.toSummary().contains("No performance issues found"));
    }

    @Test
    void analyzeDetectsIssuesAndIgnoresNonJava(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("RepoLike.java"), """
                package com.example;
                import java.util.List;
                public class RepoLike {
                    public void loop() {
                        for (int i=0;i<1;i++) { findById(i); }
                        for (String s : List.of("a")) { getAll(); }
                        while(false) { loadX(); }
                        do { searchY(); } while(false);
                        java.util.concurrent.CompletableFuture<String> f = java.util.concurrent.CompletableFuture.completedFuture("x");
                        f.get();
                        f.join();
                        block();
                        Thread.sleep(1);
                        this.findById(2);
                    }
                    Object findById(int i){return null;}
                    Object getAll(){return null;}
                    Object loadX(){return null;}
                    Object searchY(){return null;}
                    Object block(){return null;}
                }
                """);
        Files.writeString(src.resolve("Broken.java"), "class Broken { void x( }");
        Files.writeString(src.resolve("notes.txt"), "repo.findById(1); f.get(); x.block();");

        PerformanceAnalyzer analyzer = new PerformanceAnalyzer(root);
        PerformanceProfile profile = analyzer.analyze(root);

        assertEquals(1, profile.totalClasses());
        assertEquals(6, profile.totalMethods());
        assertFalse(profile.issues().isEmpty());
        assertEquals(profile.issues().size(), profile.totalIssues());
        assertTrue(profile.hasIssues());
        assertEquals(0, profile.criticalIssues());
        assertEquals(0, profile.lowIssues());
        assertEquals(profile.criticalIssues() + profile.highIssues() + profile.mediumIssues() + profile.lowIssues(), profile.totalIssues());

        assertTrue(profile.issues().stream().anyMatch(i -> "N+1 Query".equals(i.issueType())
                && "High".equals(i.severity()) && "loop".equals(i.methodName()) && "com.example.RepoLike".equals(i.className())));
        assertTrue(profile.issues().stream().anyMatch(i -> "Blocking Call in Async Context".equals(i.issueType())
                && "Medium".equals(i.severity()) && "com.example.RepoLike".equals(i.className())));
        assertTrue(profile.issues().stream().anyMatch(i -> "Blocking Call in Reactive Context".equals(i.issueType())
                && "High".equals(i.severity()) && "com.example.RepoLike".equals(i.className())));

        String summary = profile.toSummary();
        assertTrue(summary.contains("=== Performance Profile Report ==="));
        assertTrue(summary.contains("Total Classes: 1"));
        assertTrue(summary.contains("Total Methods: 6"));
        assertTrue(summary.contains("Total Issues: " + profile.totalIssues()));
        assertTrue(summary.contains("  Critical: 0"));
        assertTrue(summary.contains("  High: " + profile.highIssues()));
        assertTrue(summary.contains("  Medium: " + profile.mediumIssues()));
        assertTrue(summary.contains("  Low: 0"));
        assertFalse(summary.contains("No performance issues found"));
        for (PerformanceIssue i : profile.issues()) {
            assertNotNull(i.issueType());
            assertNotNull(i.severity());
            assertNotNull(i.className());
            assertNotNull(i.methodName());
            assertNotNull(i.description());
            assertNotNull(i.suggestion());
            assertTrue(i.lineNumber() >= 0);
            assertTrue(summary.contains(i.className()));
            assertTrue(summary.contains(i.methodName()));
        }
    }

    @Test
    void checksAndInterfacesDirectly() {
        MethodCallExpr call = StaticJavaParser.parseExpression("repo.findById(1)").asMethodCallExpr();
        List<PerformanceIssue> issues = new ArrayList<>();
        PerformanceCheck custom = (c, cls, m, out, scope) -> out.add(new PerformanceIssue("X", "Low", cls, m, "d", "s", 1));
        custom.check(call, "C", "m", issues, "repo");
        assertEquals(1, issues.size());
        assertEquals("repo", call.getScope().map(Object::toString).orElse("this"));

        new NPlus1QueryCheck().check(call, "C", "m", issues, "repo");
        assertEquals(1, issues.size());

        MethodCallExpr loopCall = StaticJavaParser.parseStatement("for(int i=0;i<1;i++){repo.findById(i);}").asForStmt()
                .getBody().asBlockStmt().getStatements().get(0).asExpressionStmt().getExpression().asMethodCallExpr();
        List<PerformanceIssue> nplus = new ArrayList<>();
        new NPlus1QueryCheck().check(loopCall, "C", "m", nplus, "repo");
        assertEquals(1, nplus.size());
        assertEquals("N+1 Query", nplus.get(0).issueType());

        MethodCallExpr nonRepo = StaticJavaParser.parseStatement("for(int i=0;i<1;i++){repo.save(i);}").asForStmt()
                .getBody().asBlockStmt().getStatements().get(0).asExpressionStmt().getExpression().asMethodCallExpr();
        List<PerformanceIssue> none = new ArrayList<>();
        new NPlus1QueryCheck().check(nonRepo, "C", "m", none, "repo");
        assertTrue(none.isEmpty());

        MethodCallExpr blocking = StaticJavaParser.parseExpression("f.get()").asMethodCallExpr();
        new SyncInAsyncCheck().check(blocking, "C", "m", issues, "f");
        new BlockingInReactiveCheck().check(StaticJavaParser.parseExpression("x.block()").asMethodCallExpr(), "C", "m", issues, "x");
        assertTrue(issues.size() >= 3);

        PerformanceProfile p = new PerformanceProfile(List.of(), 0, 0, 0, 0, 0, 0, 0);
        assertTrue(p.toSummary().contains("No performance issues found"));
    }

    @Test
    void analyzesRealFiles(@org.junit.jupiter.api.io.TempDir java.nio.file.Path root) throws Exception {
        java.nio.file.Path src = root.resolve("src/main/java/com/example");
        java.nio.file.Files.createDirectories(src);
        java.nio.file.Files.writeString(src.resolve("Svc.java"), "package com.example; class Svc { void m(){ for(int i=0;i<1;i++){ repo.findAll(); } } }");
        java.nio.file.Files.writeString(src.resolve("Skip.txt"), "not java");
        PerformanceAnalyzer analyzer = new PerformanceAnalyzer(root);
        PerformanceProfile profile = analyzer.analyze(root);
        assertTrue(profile.totalClasses() >= 1);
        assertTrue(profile.totalMethods() >= 1);
        assertNotNull(profile.issues());
    }

}
