package com.backendmcp.vaadin;

/**
 * A single layout fix applied to a Vaadin view.
 */
public record VaadinLayoutFix(
    String viewClass,
    String routePath,
    String issueType,
    String originalCode,
    String fixedCode,
    String description
) {}
