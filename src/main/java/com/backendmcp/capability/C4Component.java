package com.backendmcp.capability;

import java.util.List;

public record C4Component(
    String id,
    String name,
    String type,
    String description,
    String containerId
) {}
