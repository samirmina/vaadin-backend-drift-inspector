package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.RepositoryMethod;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class SpelResolverImpl implements SpelResolver {

    private static final Pattern SPEL_PATTERN = Pattern.compile("#\\{([^}]+)\\}");
    private static final Pattern BEAN_REF_PATTERN = Pattern.compile("@([a-zA-Z_][a-zA-Z0-9_]*)");
    private static final Pattern TYPE_REF_PATTERN = Pattern.compile("T\\(([^)]+)\\)");
    private static final Pattern ROOT_REF_PATTERN = Pattern.compile("#root\\.([a-zA-Z_][a-zA-Z0-9_.]*)");
    private static final Pattern THIS_REF_PATTERN = Pattern.compile("#this\\.([a-zA-Z_][a-zA-Z0-9_.]*)");
    private static final Pattern TARGET_REF_PATTERN = Pattern.compile("#target\\.([a-zA-Z_][a-zA-Z0-9_.]*)");
    private static final Pattern PARAM_REF_PATTERN = Pattern.compile("#([a-zA-Z_][a-zA-Z0-9_]*)");

    @Override
    public List<SpelExpression> resolve(BackendModel model) {
        List<SpelExpression> expressions = new ArrayList<>();
        
        expressions.addAll(resolveInRepositoryQueries(model.repositoryMethods()));
        expressions.addAll(resolveInAnnotations(model));
        
        return expressions;
    }

    @Override
    public List<SpelExpression> resolveInRepositoryQueries(List<RepositoryMethod> repositoryMethods) {
        List<SpelExpression> expressions = new ArrayList<>();
        
        for (RepositoryMethod method : repositoryMethods) {
            if (method.queryValue() != null && !method.queryValue().isEmpty()) {
                Matcher matcher = SPEL_PATTERN.matcher(method.queryValue());
                while (matcher.find()) {
                    String expression = matcher.group(1);
                    
                    // Build context from method parameters
                    Map<String, String> paramContext = new HashMap<>();
                    if (method.parameterNames() != null && method.parameterTypes() != null) {
                        for (int i = 0; i < Math.min(method.parameterNames().size(), method.parameterTypes().size()); i++) {
                            paramContext.put(method.parameterNames().get(i), method.parameterTypes().get(i));
                        }
                    }
                    
                    List<SpelExpression.SpelReference> references = extractReferences(expression, paramContext);
                    
                    boolean isResolvable = references.stream().allMatch(SpelExpression.SpelReference::isResolvable);
                    String resolutionError = isResolvable ? "" : 
                        references.stream().filter(r -> !r.isResolvable())
                            .map(r -> r.reference() + " (" + r.kind() + ")")
                            .collect(Collectors.joining(", "));
                    
                    expressions.add(new SpelExpression(
                        method.queryValue(),
                        "Query",
                        method.repositoryInterface() + "." + method.methodName(),
                        SpelExpression.SpelType.QUERY_PARAMETER,
                        references,
                        Map.of(),
                        isResolvable,
                        resolutionError
                    ));
                }
            }
        }
        
        return expressions;
    }

    @Override
    public List<SpelExpression> resolveInAnnotations(BackendModel model) {
        return List.of();
    }

    @Override
    public SpelExpression.SpelReference resolveReference(String reference, Map<String, String> context) {
        SpelExpression.SpelReference.ReferenceKind kind = SpelExpression.SpelReference.ReferenceKind.UNKNOWN;
        String resolvedType = "String";
        boolean isResolvable = false;
        
        if (reference.startsWith("@")) {
            kind = SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE;
            String beanName = reference.substring(1);
            isResolvable = true;
            resolvedType = "Object";
        } else if (reference.startsWith("T(")) {
            kind = SpelExpression.SpelReference.ReferenceKind.TYPE_REFERENCE;
            String typeName = reference.substring(2, reference.length() - 1);
            isResolvable = true;
            resolvedType = typeName;
        } else if (reference.startsWith("#root.")) {
            kind = SpelExpression.SpelReference.ReferenceKind.ROOT_OBJECT;
            isResolvable = true;
            resolvedType = "Object";
        } else if (reference.startsWith("#this.")) {
            kind = SpelExpression.SpelReference.ReferenceKind.THIS_REFERENCE;
            isResolvable = true;
            resolvedType = "Object";
        } else if (reference.startsWith("#target.")) {
            kind = SpelExpression.SpelReference.ReferenceKind.TARGET_REFERENCE;
            isResolvable = true;
            resolvedType = "Object";
        } else if (reference.startsWith("#")) {
            // Method parameter reference like #paramName
            kind = SpelExpression.SpelReference.ReferenceKind.METHOD_PARAMETER;
            String paramName = reference.substring(1);
            isResolvable = context.containsKey(paramName);
            resolvedType = context.getOrDefault(paramName, "String");
        } else {
            // Plain identifier - could be a method parameter without # prefix
            kind = SpelExpression.SpelReference.ReferenceKind.METHOD_PARAMETER;
            isResolvable = context.containsKey(reference);
            resolvedType = context.getOrDefault(reference, "String");
        }
        
        return new SpelExpression.SpelReference(reference, kind, resolvedType, isResolvable);
    }

    @Override
    public boolean isResolvable(SpelExpression expression) {
        return expression.isResolvable();
    }

    private List<SpelExpression.SpelReference> extractReferences(String expression, Map<String, String> context) {
        List<SpelExpression.SpelReference> references = new ArrayList<>();
        boolean anyPatternMatched = false;
        
        // Extract bean references
        Matcher beanMatcher = BEAN_REF_PATTERN.matcher(expression);
        while (beanMatcher.find()) {
            anyPatternMatched = true;
            String ref = "@" + beanMatcher.group(1);
            references.add(resolveReference(ref, context));
        }
        
        // Extract type references
        Matcher typeMatcher = TYPE_REF_PATTERN.matcher(expression);
        while (typeMatcher.find()) {
            anyPatternMatched = true;
            String ref = "T(" + typeMatcher.group(1) + ")";
            references.add(resolveReference(ref, context));
        }
        
        // Extract root references
        Matcher rootMatcher = ROOT_REF_PATTERN.matcher(expression);
        while (rootMatcher.find()) {
            anyPatternMatched = true;
            String ref = "#root." + rootMatcher.group(1);
            references.add(resolveReference(ref, context));
        }
        
        // Extract this references
        Matcher thisMatcher = THIS_REF_PATTERN.matcher(expression);
        while (thisMatcher.find()) {
            anyPatternMatched = true;
            String ref = "#this." + thisMatcher.group(1);
            references.add(resolveReference(ref, context));
        }
        
        // Extract target references
        Matcher targetMatcher = TARGET_REF_PATTERN.matcher(expression);
        while (targetMatcher.find()) {
            anyPatternMatched = true;
            String ref = "#target." + targetMatcher.group(1);
            references.add(resolveReference(ref, context));
        }
        
        // Extract parameter references (both #param and plain param)
        Matcher paramMatcher = PARAM_REF_PATTERN.matcher(expression);
        while (paramMatcher.find()) {
            anyPatternMatched = true;
            String ref = paramMatcher.group(1);
            // Only add if not already captured by other patterns
            if (!ref.startsWith("root.") && !ref.startsWith("this.") && !ref.startsWith("target.")) {
                references.add(resolveReference("#" + ref, context));
            }
        }
        
        // If no patterns matched and expression is a simple identifier, treat as parameter reference
        if (!anyPatternMatched && expression.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
            references.add(resolveReference(expression, context));
        }
        
        return references;
    }
}