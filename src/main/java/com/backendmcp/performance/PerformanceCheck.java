package com.backendmcp.performance;

import com.github.javaparser.ast.expr.MethodCallExpr;
import java.util.List;

/**
 * Strategy interface for individual performance checks.
 * Each check inspects method calls and reports issues when a pattern is detected.
 */
@FunctionalInterface
public interface PerformanceCheck {

    /**
     * Inspects a method call and adds any detected performance issues to the list.
     *
     * @param call     the method call expression to inspect
     * @param className the containing class name
     * @param methodName the containing method name
     * @param issues    the list to add findings to
     * @param scope     the scope of the method call (e.g. "this", variable name)
     */
    void check(MethodCallExpr call,
               String className,
               String methodName,
               List<PerformanceIssue> issues,
               String scope);
}
