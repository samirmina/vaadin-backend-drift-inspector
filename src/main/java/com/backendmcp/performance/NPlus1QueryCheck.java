package com.backendmcp.performance;

import com.github.javaparser.ast.expr.MethodCallExpr;
import java.util.List;

/**
 * Detects N+1 query patterns: repository-style calls (find/get/read/load/search/query)
 * made inside a loop.
 */
public class NPlus1QueryCheck implements PerformanceCheck {

    private static final String[] REPOSITORY_PREFIXES = {
        "find", "get", "read", "load", "search", "query"
    };

    @Override
    public void check(MethodCallExpr call,
                      String className,
                      String methodName,
                      List<PerformanceIssue> issues,
                      String scope) {
        String methodNameCalled = call.getNameAsString();

        boolean isRepositoryCall = false;
        for (String prefix : REPOSITORY_PREFIXES) {
            if (methodNameCalled.startsWith(prefix)) {
                isRepositoryCall = true;
                break;
            }
        }

        if (!isRepositoryCall) return;

        if (!isInsideLoop(call)) return;

        issues.add(new PerformanceIssue(
            "N+1 Query",
            "High",
            className,
            methodName,
            "Repository call '" + methodNameCalled + "' may cause N+1 query issue - called in a loop",
            methodNameCalled,
            0
        ));
    }

    private boolean isInsideLoop(MethodCallExpr call) {
        java.util.Optional<com.github.javaparser.ast.Node> current = call.getParentNode();
        while (current.isPresent()) {
            com.github.javaparser.ast.Node node = current.get();
            if (node instanceof com.github.javaparser.ast.stmt.ForStmt
                || node instanceof com.github.javaparser.ast.stmt.ForEachStmt
                || node instanceof com.github.javaparser.ast.stmt.WhileStmt
                || node instanceof com.github.javaparser.ast.stmt.DoStmt) {
                return true;
            }
            current = node.getParentNode();
        }
        return false;
    }
}
