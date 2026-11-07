package com.backendmcp.security;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class SecurityFinding {
    private final SecurityCategory category;
    private final SecuritySeverity severity;
    private final String ruleId;
    private final String className;
    private final String methodName;
    private final String description;
    private final String recommendation;

    public SecurityFinding(SecurityCategory category, SecuritySeverity severity, String ruleId,
                           String className, String methodName, String description, String recommendation) {
        this.category = category;
        this.severity = severity;
        this.ruleId = ruleId;
        this.className = className;
        this.methodName = methodName;
        this.description = description;
        this.recommendation = recommendation;
    }

    public SecurityCategory getCategory() { return category; }
    public SecuritySeverity getSeverity() { return severity; }
    public String getRuleId() { return ruleId; }
    public String getClassName() { return className; }
    public String getMethodName() { return methodName; }
    public String getDescription() { return description; }
    public String getRecommendation() { return recommendation; }
}
