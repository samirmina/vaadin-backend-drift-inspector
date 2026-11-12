package com.backendmcp.config;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.module.jsonSchema.JsonSchema;
import com.fasterxml.jackson.module.jsonSchema.factories.SchemaFactoryWrapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ConfigSchemaGenerator {

    ConfigSchemaGenerator() {
        // Package-private constructor for testing
    }

    public static String generateSchema() {
        return generateSchema(new ObjectMapper());
    }
    
    static String generateSchema(ObjectMapper mapper) {
        SchemaFactoryWrapper visitor = new SchemaFactoryWrapper();
        try {
            mapper.acceptJsonFormatVisitor(DriftInspectorConfig.class, visitor);
        } catch (JsonMappingException e) {
            throw new RuntimeException("Failed to generate schema", e);
        }
        JsonSchema schema = visitor.finalSchema();
        
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(schema);
        } catch (IOException e) {
            throw new RuntimeException("Failed to generate schema", e);
        }
    }
    
    public static void writeSchema(Path outputPath) throws IOException {
        String jsonSchema = generateSchema();
        Files.writeString(outputPath, jsonSchema);
    }

    public static void main(String[] args) throws IOException {
        Path outputPath = Path.of("drift-inspector-schema.json");
        writeSchema(outputPath);
        System.out.println("Generated JSON Schema at: " + outputPath.toAbsolutePath());
    }
}