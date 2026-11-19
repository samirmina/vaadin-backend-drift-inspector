package com.backendmcp.vaadin;

import java.util.List;

/**
 * A single accessibility issue detected in a Vaadin view.
 */
public record VaadinAccessibilityIssue(
    String viewClass,
    String routePath,
    String issueType,
    String severity,
    String description,
    String element,
    String suggestion
) {}
