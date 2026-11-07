package com.backendmcp.vaadin;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class UserFlowEdge {
    private final String from;
    private final String to;
    private final String label;
    private final String type; // static, dynamic, layout

    public UserFlowEdge(String from, String to, String label, String type) {
        this.from = from;
        this.to = to;
        this.label = label;
        this.type = type;
    }

    public String from() { return from; }
    public String to() { return to; }
    public String label() { return label; }
    public String type() { return type; }
}
