package com.backendmcp.vaadin;

import java.util.List;

public record GridColumn(
    String property,
    String header,
    String valueProvider
) {}
