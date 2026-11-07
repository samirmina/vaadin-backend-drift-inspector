package com.backendmcp.capability;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class C4Relationship {
    private final String from;
    private final String to;
    private final String label;
    private final String technology;

    public C4Relationship(String from, String to, String label, String technology) {
        this.from = from;
        this.to = to;
        this.label = label;
        this.technology = technology;
    }

    public String from() { return from; }
    public String to() { return to; }
    public String label() { return label; }
    public String technology() { return technology; }
}
