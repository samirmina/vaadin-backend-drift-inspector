package com.backendmcp.vaadin;

import java.util.List;

public record GridUsage(
    String viewClass,
    String gridFieldName,
    String itemType,
    List<GridColumn> columns
) {}
