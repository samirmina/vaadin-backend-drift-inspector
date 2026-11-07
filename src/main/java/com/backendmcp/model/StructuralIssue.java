package com.backendmcp.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class StructuralIssue {
    private final StructuralIssueType type;
    private final String location;
    private final String description;

    public StructuralIssue(StructuralIssueType type, String location, String description) {
        this.type = type;
        this.location = location;
        this.description = description;
    }

    public StructuralIssueType getType() { return type; }
    public String getLocation() { return location; }
    public String getDescription() { return description; }
}