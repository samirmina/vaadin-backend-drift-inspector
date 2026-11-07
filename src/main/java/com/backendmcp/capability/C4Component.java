package com.backendmcp.capability;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class C4Component {
    private final String id;
    private final String name;
    private final String type;
    private final String description;
    private final String containerId;

    public C4Component(String id, String name, String type, String description, String containerId) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.description = description;
        this.containerId = containerId;
    }

    public String id() { return id; }
    public String name() { return name; }
    public String type() { return type; }
    public String description() { return description; }
    public String containerId() { return containerId; }
}
