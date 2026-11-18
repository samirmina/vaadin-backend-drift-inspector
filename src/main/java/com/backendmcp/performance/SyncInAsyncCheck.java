package com.backendmcp.performance;

import com.github.javaparser.ast.expr.MethodCallExpr;
import java.util.List;
import java.util.Set;

/**
 * Detects blocking calls (get, join, getFuture, await, block) in async contexts.
 */
public class SyncInAsyncCheck implements PerformanceCheck {

    private static final Set<String> BLOCKING_CALLS = Set.of(
        "get", "join", "getFuture", "await", "block"
    );

    @Override
    public void check(MethodCallExpr call,
                      String className,
                      String methodName,
                      List<PerformanceIssue> issues,
                      String scope) {
        String methodNameCalled = call.getNameAsString();

        if (BLOCKING_CALLS.contains(methodNameCalled)) {
            issues.add(new PerformanceIssue(
                "Blocking Call in Async Context",
                "Medium",
                className,
                methodName,
                "Blocking call '" + methodNameCalled + "' in async context may block event loop",
                methodNameCalled,
                0
            ));
        }
    }
}
