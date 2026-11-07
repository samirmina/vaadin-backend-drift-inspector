package com.backendmcp.capability;

import java.util.List;

public record C4Relationship(
    String from,
    String to,
    String label,
    String technology
) {}
