package com.backendmcp.vaadin;

import java.util.List;

/**
 * A single layout issue detected in a Vaadin view.
 */
public record VaadinLayoutIssue(
    String viewClass,
    String routePath,
    String issueType,
    String severity,
    String description,
    String element,
    String suggestion
) {}
