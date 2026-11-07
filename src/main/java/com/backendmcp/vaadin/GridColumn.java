package com.backendmcp.vaadin;

public record GridColumn(
    String propertyName,
    String header,
    String valueProvider
) {}
