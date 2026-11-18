package com.backendmcp.performance;

import com.github.javaparser.ast.expr.MethodCallExpr;
import java.util.List;
import java.util.Set;

/**
 * Detects blocking calls (block, get(), await(), Thread.sleep, Thread.join)
 * in reactive contexts.
 */
public class BlockingInReactiveCheck implements PerformanceCheck {

    private static final Set<String> BLOCKING_CALLS = Set.of(
        "block", "get()", "await()", "Thread.sleep", "Thread.join"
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
                "Blocking Call in Reactive Context",
                "High",
                className,
                methodName,
                "Blocking call '" + methodNameCalled + "' in reactive context",
                methodNameCalled,
                0
            ));
        }
    }
}
