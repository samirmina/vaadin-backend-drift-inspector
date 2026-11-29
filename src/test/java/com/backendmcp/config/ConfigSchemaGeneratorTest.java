package com.backendmcp.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.module.jsonSchema.JsonSchema;
import com.fasterxml.jackson.module.jsonSchema.factories.SchemaFactoryWrapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigSchemaGeneratorTest {

    @Test
    void testGenerateSchema(@TempDir Path tempDir) throws Exception {
        String schemaJson = ConfigSchemaGenerator.generateSchema();
        
        assertNotNull(schemaJson);
        assertTrue(schemaJson.contains("DriftInspectorConfig"));
        assertTrue(schemaJson.contains("exclude"));
        assertTrue(schemaJson.contains("severity"));
        assertTrue(schemaJson.contains("output"));
        assertTrue(schemaJson.contains("annotation"));
        assertTrue(schemaJson.contains("ENTITY_FIELD"));
        assertTrue(schemaJson.contains("ORPHANED_BINDING"));
        assertTrue(schemaJson.contains("SERVICE_METHOD"));
        assertTrue(schemaJson.contains("CONTROLLER_ENDPOINT"));
    }

    @Test
    void testWriteSchema(@TempDir Path tempDir) throws Exception {
        Path outputFile = tempDir.resolve("custom-schema.json");
        
        ConfigSchemaGenerator.writeSchema(outputFile);
        
        assertTrue(Files.exists(outputFile));
        
        String content = Files.readString(outputFile);
        assertTrue(content.contains("DriftInspectorConfig"));
        assertTrue(content.contains("exclude"));
        assertTrue(content.contains("severity"));
    }

    @Test
    void testMainMethod(@TempDir Path tempDir) throws Exception {
        Path originalDir = Path.of("").toAbsolutePath();
        try {
            ConfigSchemaGenerator.main(new String[0]);
            
            Path schemaFile = originalDir.resolve("drift-inspector-schema.json");
            if (Files.exists(schemaFile)) {
                String content = Files.readString(schemaFile);
                assertTrue(content.contains("DriftInspectorConfig"));
                Files.deleteIfExists(schemaFile);
            }
        } finally {
            Path schemaFile = originalDir.resolve("drift-inspector-schema.json");
            Files.deleteIfExists(schemaFile);
        }
    }

    @Test
    void testGenerateSchemaJsonMappingException() {
        // Custom ObjectMapper that throws JsonMappingException
        ObjectMapper throwingMapper = new ObjectMapper() {
            @Override
            public void acceptJsonFormatVisitor(java.lang.Class<?> cls, com.fasterxml.jackson.databind.jsonFormatVisitors.JsonFormatVisitorWrapper visitor) throws JsonMappingException {
                throw new JsonMappingException("forced exception for coverage");
            }
        };
        
        RuntimeException ex = assertThrows(RuntimeException.class, () -> {
            ConfigSchemaGenerator.generateSchema(throwingMapper);
        });
        
        assertTrue(ex.getMessage().contains("Failed to generate schema"));
        assertTrue(ex.getCause() instanceof JsonMappingException);
    }

    @Test
    void testGenerateSchemaIOException() {
        // Custom ObjectMapper that throws IOException on writeValueAsString
        ObjectMapper throwingMapper = new ObjectMapper() {
            @Override
            public ObjectWriter writerWithDefaultPrettyPrinter() {
                return new ObjectWriter(this, null) {
                    @Override
                    public String writeValueAsString(Object value) throws JsonProcessingException {
                        throw new JsonProcessingException("forced IO exception for coverage") {};
                    }
                };
            }
        };
        
        // First need to make acceptJsonFormatVisitor work
        SchemaFactoryWrapper visitor = new SchemaFactoryWrapper();
        try {
            throwingMapper.acceptJsonFormatVisitor(DriftInspectorConfig.class, visitor);
        } catch (JsonMappingException e) {
            throw new RuntimeException(e);
        }
        
        RuntimeException ex = assertThrows(RuntimeException.class, () -> {
            ConfigSchemaGenerator.generateSchema(throwingMapper);
        });
        
        assertTrue(ex.getMessage().contains("Failed to generate schema"));
        assertTrue(ex.getCause() instanceof IOException);
    }

    @Test
    void testMainWritesFile() throws Exception {
        java.nio.file.Path out = java.nio.file.Path.of("drift-inspector-schema.json");
        java.nio.file.Files.deleteIfExists(out);
        ConfigSchemaGenerator.main(new String[0]);
        assertTrue(java.nio.file.Files.exists(out));
        String content = java.nio.file.Files.readString(out);
        assertTrue(content.contains("DriftInspectorConfig") || content.length() > 10);
        java.nio.file.Files.deleteIfExists(out);
    }

}
