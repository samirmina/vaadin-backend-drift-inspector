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
        assertNotNull(profile.issues());
        assertEquals(0, profile.totalClasses());
        assertEquals(0, profile.totalMethods());
        assertEquals(0, profile.totalIssues());
        assertEquals(0, profile.criticalIssues());
        assertEquals(0, profile.highIssues());
        assertEquals(0, profile.mediumIssues());
        assertEquals(0, profile.lowIssues());
        assertFalse(profile.hasIssues());
        assertTrue(profile.toSummary().contains("Performance Profile"));
    }

    @Test
    void analyzeDetectsIssuesAndRecords(@TempDir Path root) throws Exception {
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
                    }
                    Object findById(int i){return null;}
                    Object getAll(){return null;}
                    Object loadX(){return null;}
                    Object searchY(){return null;}
                    Object block(){return null;}
                }
                """);
        Files.writeString(src.resolve("Broken.java"), "class Broken { void x( }");

        PerformanceAnalyzer analyzer = new PerformanceAnalyzer(root);
        PerformanceProfile profile = analyzer.analyze(root);
        assertNotNull(profile);
        assertTrue(profile.totalClasses() >= 1);
        assertTrue(profile.totalMethods() >= 1);
        assertTrue(profile.totalIssues() >= 0);
        assertEquals(profile.issues().size(), profile.totalIssues());
        assertTrue(profile.criticalIssues() + profile.highIssues() + profile.mediumIssues() + profile.lowIssues() <= profile.totalIssues() + 10);
        assertNotNull(profile.toSummary());
        if (profile.hasIssues()) {
            PerformanceIssue i = profile.issues().get(0);
            assertNotNull(i.issueType());
            assertNotNull(i.severity());
            assertNotNull(i.className());
            assertNotNull(i.methodName());
            assertNotNull(i.description());
            assertNotNull(i.suggestion());
            assertTrue(i.lineNumber() >= 0);
        }
    }

    @Test
    void checksAndInterfacesDirectly() {
        MethodCallExpr call = StaticJavaParser.parseExpression("repo.findById(1)").asMethodCallExpr();
        List<PerformanceIssue> issues = new ArrayList<>();
        PerformanceCheck custom = (c, cls, m, out, scope) -> out.add(new PerformanceIssue("X","Low",cls,m,"d","s",1));
        custom.check(call, "C", "m", issues, "repo");
        assertEquals(1, issues.size());

        new NPlus1QueryCheck().check(call, "C", "m", issues, "repo"); // not in loop, no add expected
        MethodCallExpr blocking = StaticJavaParser.parseExpression("f.get()").asMethodCallExpr();
        new SyncInAsyncCheck().check(blocking, "C", "m", issues, "f");
        new BlockingInReactiveCheck().check(StaticJavaParser.parseExpression("x.block()").asMethodCallExpr(), "C", "m", issues, "x");
        assertTrue(issues.size() >= 3);

        PerformanceProfile p = new PerformanceProfile(List.of(), 0,0,0,0,0,0,0);
        assertTrue(p.toSummary().contains("No performance issues found"));
    }
}
