package com.backendmcp.analysis;

import com.backendmcp.model.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class OpenApiAnalyzer {

    private final ObjectMapper yamlMapper;
    private final ObjectMapper jsonMapper;

    public OpenApiAnalyzer() {
        this.yamlMapper = new ObjectMapper(new YAMLFactory());
        this.jsonMapper = new ObjectMapper();
    }

    public OpenApiSpec analyze(Path specFile) {
        return analyze(specFile, (com.backendmcp.config.DriftInspectorConfig) null);
    }

    public OpenApiSpec analyze(Path specFile, com.backendmcp.config.DriftInspectorConfig config) {
        try {
            String content = Files.readString(specFile);
            JsonNode rootNode = parseContent(content, specFile);
            return extractOpenApiSpec(rootNode);
        } catch (IOException e) {
            throw new RuntimeException("Failed to analyze OpenAPI spec: " + specFile, e);
        }
    }

    public OpenApiSpec analyze(Path backendRoot, Path specDir) {
        return analyze(backendRoot, specDir, null);
    }

    public OpenApiSpec analyze(Path backendRoot, Path specDir, com.backendmcp.config.DriftInspectorConfig config) {
        List<Path> specFiles = findSpecFiles(specDir);
        if (specFiles.isEmpty()) {
            specFiles = findSpecFiles(backendRoot);
        }
        if (specFiles.isEmpty()) {
            return new OpenApiSpec("3.0.0", "Unknown", "1.0.0", "");
        }
        return analyze(specFiles.get(0), config);
    }

    private List<Path> findSpecFiles(Path root) {
        List<Path> files = new ArrayList<>();
        try {
            Files.walk(root)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".yaml") || p.toString().endsWith(".yml") || p.toString().endsWith(".json"))
                .filter(p -> p.getFileName().toString().matches("(?i)(openapi|swagger|api-docs).*\\.(yaml|yml|json)"))
                .forEach(files::add);
        } catch (IOException ignored) {
        }
        return files;
    }

    private JsonNode parseContent(String content, Path specFile) throws IOException {
        if (specFile.toString().endsWith(".json")) {
            return jsonMapper.readTree(content);
        }
        return yamlMapper.readTree(content);
    }

    private OpenApiSpec extractOpenApiSpec(JsonNode root) {
        String openApiVersion = root.path("openapi").asText("3.0.0");
        String infoTitle = root.path("info").path("title").asText("Unknown API");
        String infoVersion = root.path("info").path("version").asText("1.0.0");
        
        String basePath = "";
        if (root.has("servers") && root.path("servers").isArray() && root.path("servers").size() > 0) {
            basePath = root.path("servers").get(0).path("url").asText("");
        }

        List<OpenApiEndpoint> endpoints = extractEndpoints(root.path("paths"));
        Map<String, OpenApiSchema> schemas = extractSchemas(root.path("components").path("schemas"));
        Map<String, OpenApiSecurityScheme> securitySchemes = extractSecuritySchemes(root.path("components").path("securitySchemes"));
        List<String> globalSecurity = extractGlobalSecurity(root.path("security"));

        return new OpenApiSpec(openApiVersion, infoTitle, infoVersion, basePath, endpoints, schemas, securitySchemes, globalSecurity);
    }

    private List<OpenApiEndpoint> extractEndpoints(JsonNode pathsNode) {
        List<OpenApiEndpoint> endpoints = new ArrayList<>();
        
        if (!pathsNode.isObject()) {
            return endpoints;
        }

        pathsNode.fields().forEachRemaining(entry -> {
            String path = entry.getKey();
            JsonNode pathItem = entry.getValue();
            
            List<String> httpMethods = List.of("get", "post", "put", "delete", "patch", "head", "options", "trace");
            
            for (String method : httpMethods) {
                if (pathItem.has(method)) {
                    JsonNode operation = pathItem.get(method);
                    OpenApiEndpoint endpoint = extractEndpoint(path, method.toUpperCase(), operation);
                    endpoints.add(endpoint);
                }
            }
        });
        
        return endpoints;
    }

    private OpenApiEndpoint extractEndpoint(String path, String httpMethod, JsonNode operation) {
        String operationId = operation.path("operationId").asText("");
        String summary = operation.path("summary").asText("");
        String description = operation.path("description").asText("");
        boolean deprecated = operation.path("deprecated").asBoolean(false);
        
        List<String> tags = new ArrayList<>();
        if (operation.has("tags") && operation.path("tags").isArray()) {
            operation.path("tags").forEach(tag -> tags.add(tag.asText()));
        }
        
        List<String> securityRequirements = new ArrayList<>();
        if (operation.has("security") && operation.path("security").isArray()) {
            operation.path("security").forEach(sec -> {
                if (sec.isObject()) {
                    sec.fieldNames().forEachRemaining(securityRequirements::add);
                }
            });
        }
        
        List<OpenApiParameter> parameters = extractParameters(operation.path("parameters"));
        
        OpenApiResponse successResponse = extractSuccessResponse(operation.path("responses"));
        Map<Integer, OpenApiResponse> errorResponses = extractErrorResponses(operation.path("responses"));
        
        return new OpenApiEndpoint(path, httpMethod, operationId, summary, description, parameters, successResponse, errorResponses, securityRequirements, tags, deprecated);
    }

    private List<OpenApiParameter> extractParameters(JsonNode parametersNode) {
        List<OpenApiParameter> parameters = new ArrayList<>();
        
        if (!parametersNode.isArray()) {
            return parameters;
        }
        
        for (JsonNode param : parametersNode) {
            String name = param.path("name").asText("");
            String in = param.path("in").asText("query");
            String description = param.path("description").asText("");
            boolean required = param.path("required").asBoolean(false);
            boolean deprecated = param.path("deprecated").asBoolean(false);
            boolean allowEmptyValue = param.path("allowEmptyValue").asBoolean(false);
            
            JsonNode schema = param.path("schema");
            String schemaType = schema.path("type").asText("");
            String schemaFormat = schema.path("format").asText("");
            String schemaRef = schema.path("$ref").asText("");
            
            String example = "";
            if (param.has("example")) {
                example = param.path("example").asText("");
            } else if (schema.has("example")) {
                example = schema.path("example").asText("");
            }
            
            Map<String, String> properties = new HashMap<>();
            if (schema.has("properties") && schema.path("properties").isObject()) {
                schema.path("properties").fields().forEachRemaining(entry -> {
                    properties.put(entry.getKey(), entry.getValue().path("type").asText(""));
                });
            }
            
            if (!schemaRef.isEmpty()) {
                parameters.add(new OpenApiParameter(name, in, required, schemaRef, true));
            } else {
                parameters.add(new OpenApiParameter(name, in, description, required, deprecated, allowEmptyValue, schemaType, schemaFormat, null, example, properties));
            }
        }
        
        return parameters;
    }

    private OpenApiResponse extractSuccessResponse(JsonNode responsesNode) {
        if (!responsesNode.isObject()) {
            return new OpenApiResponse("Success", "application/json", "object");
        }
        
        // Look for 2xx responses
        for (JsonNode response : responsesNode) {
            String code = response.path("code").asText("");
            if (code.startsWith("2")) {
                return extractResponse(code, response);
            }
        }
        
        // Default to first response
        if (responsesNode.isObject()) {
            Iterator<String> fieldNames = responsesNode.fieldNames();
            if (fieldNames.hasNext()) {
                String code = fieldNames.next();
                return extractResponse(code, responsesNode.get(code));
            }
        }
        
        return new OpenApiResponse("Success", "application/json", "object");
    }

    private Map<Integer, OpenApiResponse> extractErrorResponses(JsonNode responsesNode) {
        Map<Integer, OpenApiResponse> errors = new HashMap<>();
        
        if (!responsesNode.isObject()) {
            return errors;
        }
        
        responsesNode.fields().forEachRemaining(entry -> {
            String code = entry.getKey();
            try {
                int statusCode = Integer.parseInt(code);
                if (statusCode >= 400) {
                    errors.put(statusCode, extractResponse(code, entry.getValue()));
                }
            } catch (NumberFormatException ignored) {
            }
        });
        
        return errors;
    }

    private OpenApiResponse extractResponse(String code, JsonNode responseNode) {
        String description = responseNode.path("description").asText("Response " + code);
        
        String contentType = "application/json";
        String schemaType = "object";
        String schemaFormat = "";
        String schemaRef = "";
        
        if (responseNode.has("content") && responseNode.path("content").isObject()) {
            JsonNode content = responseNode.path("content");
            Iterator<String> mediaTypes = content.fieldNames();
            if (mediaTypes.hasNext()) {
                contentType = mediaTypes.next();
                JsonNode mediaType = content.path(contentType);
                JsonNode schema = mediaType.path("schema");
                
                schemaType = schema.path("type").asText("");
                schemaFormat = schema.path("format").asText("");
                schemaRef = schema.path("$ref").asText("");
                
                if (!schemaRef.isEmpty()) {
                    return new OpenApiResponse(description, contentType, schemaRef, true);
                }
            }
        }
        
        Map<String, String> headers = new HashMap<>();
        if (responseNode.has("headers") && responseNode.path("headers").isObject()) {
            responseNode.path("headers").fields().forEachRemaining(entry -> {
                headers.put(entry.getKey(), entry.getValue().path("description").asText(""));
            });
        }
        
        Map<String, String> examples = new HashMap<>();
        if (responseNode.has("content") && responseNode.path("content").isObject()) {
            JsonNode content = responseNode.path("content");
            content.fields().forEachRemaining(mediaEntry -> {
                JsonNode mediaType = mediaEntry.getValue();
                if (mediaType.has("examples") && mediaType.path("examples").isObject()) {
                    mediaType.path("examples").fields().forEachRemaining(exEntry -> {
                        examples.put(exEntry.getKey(), exEntry.getValue().path("value").toString());
                    });
                }
            });
        }
        
        return new OpenApiResponse(description, contentType, schemaType, schemaFormat, schemaRef, headers, examples);
    }

    private Map<String, OpenApiSchema> extractSchemas(JsonNode schemasNode) {
        Map<String, OpenApiSchema> schemas = new HashMap<>();
        
        if (!schemasNode.isObject()) {
            return schemas;
        }
        
        schemasNode.fields().forEachRemaining(entry -> {
            String schemaName = entry.getKey();
            JsonNode schemaNode = entry.getValue();
            schemas.put(schemaName, extractSchema(schemaName, schemaNode));
        });
        
        return schemas;
    }

    private OpenApiSchema extractSchema(String name, JsonNode schemaNode) {
        String type = schemaNode.path("type").asText("object");
        String format = schemaNode.path("format").asText("");
        String description = schemaNode.path("description").asText("");
        String title = schemaNode.path("title").asText(name);
        
        List<String> required = new ArrayList<>();
        if (schemaNode.has("required") && schemaNode.path("required").isArray()) {
            schemaNode.path("required").forEach(req -> required.add(req.asText()));
        }
        
        Map<String, OpenApiSchema> properties = new HashMap<>();
        if (schemaNode.has("properties") && schemaNode.path("properties").isObject()) {
            schemaNode.path("properties").fields().forEachRemaining(entry -> {
                properties.put(entry.getKey(), extractSchema(entry.getKey(), entry.getValue()));
            });
        }
        
        OpenApiSchema items = null;
        if (schemaNode.has("items")) {
            items = extractSchema("item", schemaNode.path("items"));
        }
        
        Map<String, String> enumValues = new HashMap<>();
        if (schemaNode.has("enum") && schemaNode.path("enum").isArray()) {
            schemaNode.path("enum").forEach(val -> enumValues.put(val.asText(), val.asText()));
        }
        
        String example = schemaNode.path("example").asText("");
        String defaultValue = schemaNode.path("default").asText("");
        String discriminator = schemaNode.path("discriminator").path("propertyName").asText("");
        
        Map<String, OpenApiSchema> allOf = new HashMap<>();
        if (schemaNode.has("allOf") && schemaNode.path("allOf").isArray()) {
            for (int i = 0; i < schemaNode.path("allOf").size(); i++) {
                allOf.put("allOf_" + i, extractSchema("allOf_" + i, schemaNode.path("allOf").get(i)));
            }
        }
        
        Map<String, OpenApiSchema> anyOf = new HashMap<>();
        if (schemaNode.has("anyOf") && schemaNode.path("anyOf").isArray()) {
            for (int i = 0; i < schemaNode.path("anyOf").size(); i++) {
                anyOf.put("anyOf_" + i, extractSchema("anyOf_" + i, schemaNode.path("anyOf").get(i)));
            }
        }
        
        Map<String, OpenApiSchema> oneOf = new HashMap<>();
        if (schemaNode.has("oneOf") && schemaNode.path("oneOf").isArray()) {
            for (int i = 0; i < schemaNode.path("oneOf").size(); i++) {
                oneOf.put("oneOf_" + i, extractSchema("oneOf_" + i, schemaNode.path("oneOf").get(i)));
            }
        }
        
        Map<String, String> xml = new HashMap<>();
        if (schemaNode.has("xml") && schemaNode.path("xml").isObject()) {
            schemaNode.path("xml").fields().forEachRemaining(entry -> {
                xml.put(entry.getKey(), entry.getValue().asText());
            });
        }
        
        boolean nullable = schemaNode.path("nullable").asBoolean(false);
        boolean deprecated = schemaNode.path("deprecated").asBoolean(false);
        boolean readOnly = schemaNode.path("readOnly").asBoolean(false);
        boolean writeOnly = schemaNode.path("writeOnly").asBoolean(false);
        
        if (!schemaNode.path("$ref").asText("").isEmpty()) {
            return new OpenApiSchema(schemaNode.path("$ref").asText(), true);
        }
        
        return new OpenApiSchema(type, format, "", description, title, required, properties, items, enumValues, example, defaultValue, discriminator, allOf, anyOf, oneOf, xml, nullable, deprecated, readOnly, writeOnly);
    }

    private Map<String, OpenApiSecurityScheme> extractSecuritySchemes(JsonNode securitySchemesNode) {
        Map<String, OpenApiSecurityScheme> schemes = new HashMap<>();
        
        if (!securitySchemesNode.isObject()) {
            return schemes;
        }
        
        securitySchemesNode.fields().forEachRemaining(entry -> {
            String name = entry.getKey();
            JsonNode schemeNode = entry.getValue();
            
            String type = schemeNode.path("type").asText("");
            String description = schemeNode.path("description").asText("");
            String scheme = schemeNode.path("scheme").asText("");
            String bearerFormat = schemeNode.path("bearerFormat").asText("");
            String openIdConnectUrl = schemeNode.path("openIdConnectUrl").asText("");
            
            List<String> flows = new ArrayList<>();
            Map<String, String> flowDetails = new HashMap<>();
            
            if (schemeNode.has("flows") && schemeNode.path("flows").isObject()) {
                schemeNode.path("flows").fields().forEachRemaining(flowEntry -> {
                    flows.add(flowEntry.getKey());
                    flowEntry.getValue().fields().forEachRemaining(detail -> {
                        flowDetails.put(flowEntry.getKey() + "." + detail.getKey(), detail.getValue().asText());
                    });
                });
            }
            
            schemes.put(name, new OpenApiSecurityScheme(type, description, "", "", scheme, bearerFormat, openIdConnectUrl, flows, flowDetails));
        });
        
        return schemes;
    }

    private List<String> extractGlobalSecurity(JsonNode securityNode) {
        List<String> security = new ArrayList<>();
        
        if (!securityNode.isArray()) {
            return security;
        }
        
        for (JsonNode sec : securityNode) {
            if (sec.isObject()) {
                sec.fieldNames().forEachRemaining(security::add);
            }
        }
        
        return security;
    }
}