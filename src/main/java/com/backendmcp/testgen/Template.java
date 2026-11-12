package com.backendmcp.testgen;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Represents a parameterized test template.
 */
public record Template(
    String name,
    String type,           // controller, service, repository, vaadin-view, dto, entity
    String content,        // Template content with placeholders
    Map<String, String> placeholders,  // placeholder -> description
    String outputPathPattern  // e.g., "src/test/java/{package}/{className}Test.java"
) {
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{([^}]+)\\}\\}");
    private static final Pattern FUNCTION_PATTERN = Pattern.compile("(\\w+)\\?(\\w+)");

    /**
     * Render the template with the given values.
     * Supports special functions:
     * - {{var?uncap_first}} - uncapitalize first letter
     * - {{var?cap_first}} - capitalize first letter
     * - {{var?default_value}} - provide default value based on type
     */
    public String render(Map<String, String> values) {
        String rendered = content;
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(rendered);
        StringBuffer sb = new StringBuffer();
        
        while (matcher.find()) {
            String fullMatch = matcher.group(1); // e.g., "serviceClass?uncap_first"
            Matcher funcMatcher = FUNCTION_PATTERN.matcher(fullMatch);
            String replacement;
            
            if (funcMatcher.matches()) {
                String varName = funcMatcher.group(1);
                String function = funcMatcher.group(2);
                String value = values.getOrDefault(varName, "");
                replacement = applyFunction(value, function, varName);
            } else {
                replacement = values.getOrDefault(fullMatch, "");
            }
            
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
    
    private String applyFunction(String value, String function, String varName) {
        return switch (function) {
            case "uncap_first" -> uncapitalize(value);
            case "cap_first" -> capitalize(value);
            case "default_value" -> getDefaultValue(value, varName);
            default -> value;
        };
    }
    
    private String uncapitalize(String str) {
        if (str == null || str.isEmpty()) return str;
        return Character.toLowerCase(str.charAt(0)) + str.substring(1);
    }
    
    private String capitalize(String str) {
        if (str == null || str.isEmpty()) return str;
        return Character.toUpperCase(str.charAt(0)) + str.substring(1);
    }
    
    private String getDefaultValue(String value, String varName) {
        if (!value.isEmpty()) return value;
        
        // Provide sensible defaults based on variable name
        if (varName.contains("idType") || varName.contains("IdType")) {
            return "1L";
        }
        if (varName.contains("basePath")) {
            return "/api/test";
        }
        if (varName.contains("routePath")) {
            return "test";
        }
        return "";
    }
    
    /**
     * Generate output path from values.
     */
    public String generateOutputPath(Map<String, String> values) {
        String path = outputPathPattern;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String placeholder = "{" + entry.getKey() + "}";
            path = path.replace(placeholder, entry.getValue());
        }
        return path;
    }
}