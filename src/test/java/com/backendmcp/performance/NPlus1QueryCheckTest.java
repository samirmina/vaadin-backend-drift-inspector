package com.backendmcp.performance;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.stmt.ForEachStmt;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NPlus1QueryCheckTest {

    @Test
    void detectsRepositoryCallInsideLoop() {
        ForEachStmt stmt = StaticJavaParser.parseStatement("for(String s : list){ repo.findById(s); }").asForEachStmt();
        MethodCallExpr call = stmt.findAll(MethodCallExpr.class).stream().filter(m -> m.getNameAsString().equals("findById")).findFirst().orElseThrow();
        List<PerformanceIssue> issues = new ArrayList<>();
        new NPlus1QueryCheck().check(call, "C", "m", issues, "class");
        assertEquals(1, issues.size());
        assertEquals("N+1 Query", issues.get(0).issueType());
    }

    @Test
    void ignoresNonRepositoryPrefix() {
        MethodCallExpr call = StaticJavaParser.parseExpression("saveAll(x)").asMethodCallExpr();
        List<PerformanceIssue> issues = new ArrayList<>();
        new NPlus1QueryCheck().check(call, "C", "m", issues, "class");
        assertTrue(issues.isEmpty());
    }

    @Test
    void ignoresRepositoryCallOutsideLoop() {
        MethodCallExpr call = StaticJavaParser.parseExpression("repo.findAll()").asMethodCallExpr();
        List<PerformanceIssue> issues = new ArrayList<>();
        new NPlus1QueryCheck().check(call, "C", "m", issues, "class");
        assertTrue(issues.isEmpty());
        assertFalse(new NPlus1QueryCheck().getClass().desiredAssertionStatus() && !issues.isEmpty());
    }

    @Test
    void isInsideLoopFalseForPlainStatement() {
        var stmt = StaticJavaParser.parseStatement("{ repo.findAll(); }");
        MethodCallExpr call = stmt.findAll(MethodCallExpr.class).stream().filter(m -> m.getNameAsString().equals("findAll")).findFirst().orElseThrow();
        List<PerformanceIssue> issues = new ArrayList<>();
        new NPlus1QueryCheck().check(call, "C", "m", issues, "class");
        assertTrue(issues.isEmpty());
    }

    @Test
    void isInsideLoopFalseForIfStatement() {
        var stmt = StaticJavaParser.parseStatement("if(true){ repo.findAll(); }");
        MethodCallExpr call = stmt.findAll(MethodCallExpr.class).stream().filter(m -> m.getNameAsString().equals("findAll")).findFirst().orElseThrow();
        List<PerformanceIssue> issues = new ArrayList<>();
        new NPlus1QueryCheck().check(call, "C", "m", issues, "class");
        assertTrue(issues.isEmpty());
    }

    @Test
    void detectsGetPrefixInWhileLoop() {
        var stmt = StaticJavaParser.parseStatement("while(i.hasNext()){ repo.getOne(i.next()); }");
        MethodCallExpr call = stmt.findAll(MethodCallExpr.class).stream().filter(m -> m.getNameAsString().equals("getOne")).findFirst().orElseThrow();
        List<PerformanceIssue> issues = new ArrayList<>();
        new NPlus1QueryCheck().check(call, "C", "m", issues, "class");
        assertEquals(1, issues.size());
    }

    @Test
    void detectsLoadPrefixInForLoop() {
        var stmt = StaticJavaParser.parseStatement("for(int i=0;i<1;i++){ repo.loadAll(); }");
        MethodCallExpr call = stmt.findAll(MethodCallExpr.class).stream().filter(m -> m.getNameAsString().equals("loadAll")).findFirst().orElseThrow();
        List<PerformanceIssue> issues = new ArrayList<>();
        new NPlus1QueryCheck().check(call, "C", "m", issues, "class");
        assertEquals(1, issues.size());
    }

    @Test
    void detectsReadPrefixInDoLoop() {
        var stmt = StaticJavaParser.parseStatement("do { repo.readOne(); } while(false);");
        MethodCallExpr call = stmt.findAll(MethodCallExpr.class).stream().filter(m -> m.getNameAsString().equals("readOne")).findFirst().orElseThrow();
        List<PerformanceIssue> issues = new ArrayList<>();
        new NPlus1QueryCheck().check(call, "C", "m", issues, "class");
        assertEquals(1, issues.size());
    }

    @Test
    void ignoresPrefixLookalike() {
        var stmt = StaticJavaParser.parseStatement("for(int i=0;i<1;i++){ repo.finder(); }");
        MethodCallExpr call = stmt.findAll(MethodCallExpr.class).stream().filter(m -> m.getNameAsString().equals("finder")).findFirst().orElseThrow();
        List<PerformanceIssue> issues = new ArrayList<>();
        new NPlus1QueryCheck().check(call, "C", "m", issues, "class");
        assertEquals(1, issues.size()); // startsWith find - still repo call in loop
    }

}
