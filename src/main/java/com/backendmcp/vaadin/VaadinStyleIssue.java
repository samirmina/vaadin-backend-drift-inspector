package com.backendmcp.vaadin;

import java.util.List;

/**
 * A single styling issue detected in a Vaadin view.
 */
public record VaadinStyleIssue(
    String viewClass,
    String routePath,
    String issueType,
    String severity,
    String description,
    String element,
    String suggestion
) {}
