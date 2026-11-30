package com.backendmcp.performance;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class PerformanceAnalyzer {

    private final JavaParser parser;
    private final List<PerformanceCheck> checks;

    public PerformanceAnalyzer(Path backendRoot) {
        this.parser = new JavaParser();
        this.checks = List.of(
            new NPlus1QueryCheck(),
            new SyncInAsyncCheck(),
            new BlockingInReactiveCheck()
        );
    }

    public PerformanceProfile analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public PerformanceProfile analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {
        List<PerformanceIssue> allIssues = new ArrayList<>();
        AtomicInteger totalClasses = new AtomicInteger(0);
        AtomicInteger totalMethods = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        int[] counts = analyzeFile(file, allIssues);
                        totalClasses.addAndGet(counts[0]);
                        totalMethods.addAndGet(counts[1]);
                    } catch (Exception e) {
                        // Skip parse errors
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory", e);
        }

        List<PerformanceIssue> filteredIssues = com.backendmcp.model.FindingFilter.filter(
                allIssues, PerformanceIssue::severity, PerformanceIssue::confidence, PerformanceIssue::ruleId, config);

        int criticalIssues = (int) filteredIssues.stream()
            .filter(i -> "Critical".equalsIgnoreCase(i.severity()))
            .count();
        int highIssues = (int) filteredIssues.stream()
            .filter(i -> "High".equalsIgnoreCase(i.severity()))
            .count();
        int mediumIssues = (int) filteredIssues.stream()
            .filter(i -> "Medium".equalsIgnoreCase(i.severity()))
            .count();
        int lowIssues = (int) filteredIssues.stream()
            .filter(i -> "Low".equalsIgnoreCase(i.severity()))
            .count();

        return new PerformanceProfile(
            filteredIssues,
            totalClasses.get(),
            totalMethods.get(),
            filteredIssues.size(),
            criticalIssues,
            highIssues,
            mediumIssues,
            lowIssues
        );
    }

    private int[] analyzeFile(Path file, List<PerformanceIssue> issues) {
        AtomicInteger classCount = new AtomicInteger(0);
        AtomicInteger methodCount = new AtomicInteger(0);

        try {
            CompilationUnit cu = parser.parse(file).getResult().orElseThrow();

            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                classCount.incrementAndGet();

                clazz.getMethods().forEach(method -> {
                    String methodName = method.getNameAsString();
                    methodCount.incrementAndGet();

                    method.getBody().ifPresent(body ->
                        analyzeMethodBody(body, className, methodName, issues));
                });
            });
        } catch (Exception e) {
            // Skip parse errors
        }

        return new int[]{classCount.get(), methodCount.get()};
    }

    private void analyzeMethodBody(BlockStmt block,
                                   String className,
                                   String methodName,
                                   List<PerformanceIssue> issues) {
        block.getStatements().forEach(stmt ->
            analyzeStatement(stmt, className, methodName, issues));
    }

    private void analyzeStatement(Statement stmt,
                                  String className,
                                  String methodName,
                                   List<PerformanceIssue> issues) {

        stmt.findAll(MethodCallExpr.class).forEach(call ->
            analyzeMethodCall(call, className, methodName, issues));

        stmt.findAll(BlockStmt.class).forEach(block ->
            analyzeMethodBody(block, className, methodName, issues));
    }

    private void analyzeMethodCall(MethodCallExpr call,
                                   String className,
                                   String methodName,
                                   List<PerformanceIssue> issues) {
        String scope = call.getScope()
            .map(s -> s.toString())
            .orElse("this");

        for (PerformanceCheck check : checks) {
            check.check(call, className, methodName, issues, scope);
        }
    }
}
