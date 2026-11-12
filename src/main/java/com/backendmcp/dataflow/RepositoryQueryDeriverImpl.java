package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.EntityField;
import com.backendmcp.backend.RepositoryMethod;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class RepositoryQueryDeriverImpl implements RepositoryQueryDeriver {

    private static final Pattern PARAM_PATTERN = Pattern.compile("By(.+)");
    private static final Pattern ORDER_BY_PATTERN = Pattern.compile("OrderBy(.+?)(Asc|Desc)");
    private static final Pattern PROJECTION_PATTERN = Pattern.compile("^(.+\\.)?([A-Z][a-zA-Z0-9]*)$");

    @Override
    public List<RepositoryQuery> derive(BackendModel model) {
        List<RepositoryQuery> queries = new ArrayList<>();
        
        for (RepositoryMethod method : model.repositoryMethods()) {
            queries.add(deriveFromMethod(method, model));
        }
        
        return queries;
    }

    @Override
    public RepositoryQuery deriveFromMethod(RepositoryMethod method, BackendModel model) {
        RepositoryQuery.QueryOrigin origin = convertQueryType(method.queryType());
        String rawQuery = method.queryValue();
        String derivedQuery = "";
        List<String> parameters = new ArrayList<>(method.parameterNames());
        List<String> returnTypes = List.of(method.returnType());
        List<SpelExpression> spelExpressions = extractSpelExpressions(method);
        boolean hasEntityGraph = !method.entityGraphAttributes().isEmpty();
        List<String> entityGraphAttributes = method.entityGraphAttributes();
        boolean isModifying = method.isModifying();
        boolean isNative = method.isNative();
        String lockMode = method.lockMode();
        RepositoryQuery.QueryComplexity complexity = determineComplexity(method, model);

        // Derive query from method name if not annotated
        if (origin == RepositoryQuery.QueryOrigin.DERIVED_METHOD_NAME || origin == RepositoryQuery.QueryOrigin.UNKNOWN) {
            derivedQuery = deriveQueryFromMethodName(method.methodName(), extractEntityType(method.returnType()));
            origin = RepositoryQuery.QueryOrigin.DERIVED_METHOD_NAME;
        } else if (origin == RepositoryQuery.QueryOrigin.ANNOTATED_QUERY) {
            derivedQuery = rawQuery;
        }

        return new RepositoryQuery(
            method.repositoryInterface(),
            method.methodName(),
            origin,
            rawQuery,
            derivedQuery,
            parameters,
            returnTypes,
            spelExpressions,
            hasEntityGraph,
            entityGraphAttributes,
            isModifying,
            isNative,
            lockMode,
            complexity
        );
    }

    @Override
    public String deriveQueryFromMethodName(String methodName, String entityType) {
        String prefix = "";
        String remainder = methodName;
        
        // Handle count, exists, delete, find, get, read, query, search, stream
        if (methodName.startsWith("count")) {
            prefix = "COUNT";
            remainder = methodName.substring(5);
        } else if (methodName.startsWith("exists")) {
            prefix = "EXISTS";
            remainder = methodName.substring(6);
        } else if (methodName.startsWith("delete") || methodName.startsWith("remove")) {
            prefix = "DELETE";
            remainder = methodName.replaceFirst("^(delete|remove)", "");
        } else if (methodName.startsWith("find")) {
            prefix = "SELECT";
            remainder = methodName.substring(4);
        } else if (methodName.startsWith("get") || methodName.startsWith("read")) {
            prefix = "SELECT";
            remainder = methodName.replaceFirst("^(get|read)", "");
        } else if (methodName.startsWith("query") || methodName.startsWith("search")) {
            prefix = "SELECT";
            remainder = methodName.replaceFirst("^(query|search)", "");
        } else if (methodName.startsWith("stream")) {
            prefix = "STREAM";
            remainder = methodName.substring(6);
        }

        if (remainder.isEmpty()) {
            return prefix + " * FROM " + entityType;
        }

        // Extract condition part after By
        Matcher matcher = PARAM_PATTERN.matcher(remainder);
        if (!matcher.find()) {
            return prefix + " * FROM " + entityType;
        }

        String conditionPart = matcher.group(1);
        String whereClause = parseConditionPart(conditionPart);
        
        // Check for ordering
        String orderBy = extractOrderByFromCondition(conditionPart);
        
        StringBuilder query = new StringBuilder();
        query.append(prefix).append(" * FROM ").append(entityType);
        if (!whereClause.isEmpty()) {
            query.append(" WHERE ").append(whereClause);
        }
        if (!orderBy.isEmpty()) {
            query.append(" ORDER BY ").append(orderBy);
        }
        
        return query.toString();
    }

    private String parseConditionPart(String conditionPart) {
        // Parse conditions like "UsernameAndEmail" or "EmailAndActiveTrue"
        // This is a simplified parser - real implementation would be more sophisticated
        StringBuilder where = new StringBuilder();
        
        // Split by And/Or but keep the operators
        String[] parts = conditionPart.split("(?=(And|Or))|(?<=And|Or)");
        
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.equals("And") || part.equals("Or")) {
                where.append(" ").append(part.toUpperCase()).append(" ");
            } else {
                // Convert property name to column name (camelCase to snake_case)
                String property = part;
                // Handle boolean True/False suffixes
                if (property.endsWith("True")) {
                    property = property.substring(0, property.length() - 4);
                    where.append(camelToSnake(property)).append(" = true");
                } else if (property.endsWith("False")) {
                    property = property.substring(0, property.length() - 5);
                    where.append(camelToSnake(property)).append(" = false");
                } else if (property.endsWith("NotNull")) {
                    property = property.substring(0, property.length() - 7);
                    where.append(camelToSnake(property)).append(" IS NOT NULL");
                } else if (property.endsWith("Null")) {
                    property = property.substring(0, property.length() - 4);
                    where.append(camelToSnake(property)).append(" IS NULL");
                } else if (property.endsWith("LessThan")) {
                    property = property.substring(0, property.length() - 8);
                    where.append(camelToSnake(property)).append(" < ?");
                } else if (property.endsWith("GreaterThan")) {
                    property = property.substring(0, property.length() - 11);
                    where.append(camelToSnake(property)).append(" > ?");
                } else if (property.endsWith("Like")) {
                    property = property.substring(0, property.length() - 4);
                    where.append(camelToSnake(property)).append(" LIKE ?");
                } else if (property.endsWith("Containing")) {
                    property = property.substring(0, property.length() - 10);
                    where.append(camelToSnake(property)).append(" LIKE ?");
                } else if (property.endsWith("StartingWith")) {
                    property = property.substring(0, property.length() - 12);
                    where.append(camelToSnake(property)).append(" LIKE ?");
                } else if (property.endsWith("EndingWith")) {
                    property = property.substring(0, property.length() - 11);
                    where.append(camelToSnake(property)).append(" LIKE ?");
                } else if (property.endsWith("Between")) {
                    property = property.substring(0, property.length() - 7);
                    where.append(camelToSnake(property)).append(" BETWEEN ? AND ?");
                } else if (property.endsWith("In")) {
                    property = property.substring(0, property.length() - 2);
                    where.append(camelToSnake(property)).append(" IN (?)");
                } else {
                    where.append(camelToSnake(property)).append(" = ?");
                }
                
                // Add AND if next part is not And/Or
                if (i < parts.length - 1 && !parts[i + 1].equals("And") && !parts[i + 1].equals("Or")) {
                    where.append(" AND ");
                }
            }
        }
        
        return where.toString();
    }

    private String extractOrderByFromCondition(String conditionPart) {
        // Check for OrderBy in the method name
        Matcher matcher = ORDER_BY_PATTERN.matcher(conditionPart);
        if (matcher.find()) {
            String field = matcher.group(1);
            String direction = matcher.group(2);
            return camelToSnake(field) + " " + direction.toUpperCase();
        }
        return "";
    }

    private String camelToSnake(String camelCase) {
        return camelCase.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
    }

    @Override
    public List<String> extractParametersFromMethodName(String methodName) {
        Matcher matcher = PARAM_PATTERN.matcher(methodName);
        if (!matcher.find()) {
            return List.of();
        }

        String conditionPart = matcher.group(1);
        // Remove OrderBy part from condition
        conditionPart = conditionPart.replaceAll("OrderBy[A-Z][a-zA-Z0-9]*(Asc|Desc)", "");
        
        List<String> params = new ArrayList<>();
        
        // Split by And/Or but keep the operators
        String[] parts = conditionPart.split("(?=(And|Or))|(?<=And|Or)");
        
        for (String part : parts) {
            if (part.equals("And") || part.equals("Or")) continue;
            
            // Check if this part ends with True/False - these don't introduce parameters
            if (part.endsWith("True") || part.endsWith("False")) {
                continue;
            }
            
            // Remove suffixes like True, False, Null, LessThan, etc.
            String param = part
                .replaceAll("True$", "")
                .replaceAll("False$", "")
                .replaceAll("Null$", "")
                .replaceAll("NotNull$", "")
                .replaceAll("LessThan$", "")
                .replaceAll("GreaterThan$", "")
                .replaceAll("Like$", "")
                .replaceAll("Containing$", "")
                .replaceAll("StartingWith$", "")
                .replaceAll("EndingWith$", "")
                .replaceAll("Between$", "")
                .replaceAll("In$", "");
            if (!param.isEmpty()) {
                params.add(camelToSnake(param));
            }
        }
        
        return params;
    }

    @Override
    public Map<String, String> extractOrderByFromMethodName(String methodName) {
        Map<String, String> orderBy = new LinkedHashMap<>();
        Matcher matcher = ORDER_BY_PATTERN.matcher(methodName);
        while (matcher.find()) {
            String field = matcher.group(1); // PascalCase property name
            // Convert first letter to lowercase for camelCase
            if (!field.isEmpty()) {
                field = Character.toLowerCase(field.charAt(0)) + field.substring(1);
            }
            String direction = matcher.group(2).toUpperCase();
            orderBy.put(field, direction);
        }
        return orderBy;
    }

    @Override
    public Optional<String> extractProjectionFromReturnType(String returnType) {
        // Check if return type is a projection interface/class (not entity, not List, not Optional)
        if (returnType.startsWith("java.util.") || returnType.startsWith("java.lang.") || returnType.startsWith("java.util.Optional")) {
            return Optional.empty();
        }
        
        Matcher matcher = PROJECTION_PATTERN.matcher(returnType);
        if (matcher.matches()) {
            String className = matcher.group(2);
            // Heuristic: projection names often end with Summary, View, Projection, DTO
            if (className.matches(".*(Summary|View|Projection|DTO|Dto)$")) {
                return Optional.of(className);
            }
        }
        return Optional.empty();
    }

    private List<SpelExpression> extractSpelExpressions(RepositoryMethod method) {
        List<SpelExpression> spelExpressions = new ArrayList<>();
        if (method.queryValue() != null && !method.queryValue().isEmpty()) {
            Matcher matcher = Pattern.compile("#\\{([^}]+)\\}").matcher(method.queryValue());
            while (matcher.find()) {
                String expression = matcher.group(1);
                spelExpressions.add(new SpelExpression(
                    method.queryValue(),
                    "Query",
                    method.repositoryInterface() + "." + method.methodName(),
                    SpelExpression.SpelType.QUERY_PARAMETER,
                    List.of(new SpelExpression.SpelReference(
                        expression,
                        SpelExpression.SpelReference.ReferenceKind.UNKNOWN,
                        "String",
                        true
                    )),
                    Map.of(),
                    true,
                    ""
                ));
            }
        }
        return spelExpressions;
    }

    private String extractEntityType(String returnType) {
        // Extract entity type from return type like List<User>, Optional<User>, User
        if (returnType.contains("<")) {
            int start = returnType.indexOf("<") + 1;
            int end = returnType.lastIndexOf(">");
            if (start < end) {
                return returnType.substring(start, end);
            }
        }
        return returnType;
    }

    private RepositoryQuery.QueryComplexity determineComplexity(RepositoryMethod method, BackendModel model) {
        if (method.isNative() || (method.queryValue() != null && method.queryValue().contains("JOIN"))) {
            return RepositoryQuery.QueryComplexity.COMPLEX;
        }
        RepositoryQuery.QueryOrigin origin = convertQueryType(method.queryType());
        if (origin == RepositoryQuery.QueryOrigin.DERIVED_METHOD_NAME) {
            String methodName = method.methodName();
            if (methodName.contains("And") || methodName.contains("Or") || methodName.contains("OrderBy")) {
                // Check if returned entity has collection relationships that could cause N+1
                String entityType = extractEntityType(method.returnType());
                if (hasCollectionRelationships(entityType, model)) {
                    return RepositoryQuery.QueryComplexity.POTENTIALLY_N_PLUS_ONE;
                }
                return RepositoryQuery.QueryComplexity.MODERATE;
            }
            // Check for N+1 risk even for simple derived methods
            String entityType = extractEntityType(method.returnType());
            if (hasCollectionRelationships(entityType, model)) {
                return RepositoryQuery.QueryComplexity.POTENTIALLY_N_PLUS_ONE;
            }
            return RepositoryQuery.QueryComplexity.SIMPLE;
        }
        // For annotated queries returning entities with collections, potential N+1 risk
        String entityType = extractEntityType(method.returnType());
        if (hasCollectionRelationships(entityType, model)) {
            return RepositoryQuery.QueryComplexity.POTENTIALLY_N_PLUS_ONE;
        }
        return RepositoryQuery.QueryComplexity.MODERATE;
    }

    private boolean hasCollectionRelationships(String entityType, BackendModel model) {
        if (entityType == null || entityType.isEmpty()) return false;
        
        // Check entity fields for OneToMany or ManyToMany relationships
        for (EntityField ef : model.entityFields()) {
            if (ef.entityClass().equals(entityType) || ef.entityClass().endsWith("." + entityType)) {
                String fieldType = ef.fieldType();
                // Check for collection types indicating OneToMany/ManyToMany
                if (fieldType.startsWith("List<") || fieldType.startsWith("Set<") 
                    || fieldType.startsWith("Collection<") || fieldType.startsWith("java.util.List")
                    || fieldType.startsWith("java.util.Set") || fieldType.startsWith("java.util.Collection")) {
                    return true;
                }
            }
        }
        return false;
    }

    private RepositoryQuery.QueryOrigin convertQueryType(RepositoryMethod.QueryType type) {
        return switch (type) {
            case DERIVED -> RepositoryQuery.QueryOrigin.DERIVED_METHOD_NAME;
            case ANNOTATED_QUERY -> RepositoryQuery.QueryOrigin.ANNOTATED_QUERY;
            case NAMED_QUERY -> RepositoryQuery.QueryOrigin.NAMED_QUERY;
            case SPECIFICATION -> RepositoryQuery.QueryOrigin.SPECIFICATION;
            case QUERY_BY_EXAMPLE -> RepositoryQuery.QueryOrigin.QUERY_BY_EXAMPLE;
            case ENTITY_GRAPH -> RepositoryQuery.QueryOrigin.ENTITY_GRAPH;
            case PROJECTION -> RepositoryQuery.QueryOrigin.PROJECTION;
            case DELETE_QUERY -> RepositoryQuery.QueryOrigin.ANNOTATED_QUERY;
            default -> RepositoryQuery.QueryOrigin.UNKNOWN;
        };
    }
}