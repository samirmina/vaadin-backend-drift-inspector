package com.backendmcp.capability;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class C4Container {
    private final String id;
    private final String name;
    private final String technology;
    private final String description;

    public C4Container(String id, String name, String technology, String description) {
        this.id = id;
        this.name = name;
        this.technology = technology;
        this.description = description;
    }

    public String id() { return id; }
    public String name() { return name; }
    public String technology() { return technology; }
    public String description() { return description; }
}
