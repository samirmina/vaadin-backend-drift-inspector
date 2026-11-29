package com.backendmcp.analysis;

import com.backendmcp.model.OpenApiSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class OpenApiAnalyzerKill5Test {
    @TempDir Path root;

    @Test
    void analyzeDirectoryWithNoSpecFilesReturnsDefault() throws Exception {
        Files.createDirectories(root.resolve("src"));
        Files.writeString(root.resolve("src/App.java"), "class App {}");
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(root, root.resolve("src"));
        assertEquals("3.0.0", spec.openApiVersion());
        assertEquals("Unknown", spec.infoTitle());
    }

    @Test
    void findSpecFilesIgnoresNonSpecYamlJson() throws Exception {
        Files.writeString(root.resolve("config.yaml"), "key: value");
        Files.writeString(root.resolve("data.json"), "{}");
        Files.writeString(root.resolve("readme.yml"), "a: b");
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(root, root);
        assertEquals("Unknown", spec.infoTitle());
    }

    @Test
    void responsesWithoutCodeUseFirstResponse() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {
              "openapi": "3.0.1",
              "info": {"title":"T","version":"1"},
              "paths": {
                "/x": {
                  "get": {
                    "operationId":"getX",
                    "responses": {
                      "default": {"description":"ok","content":{"application/json":{"schema":{"type":"string"}}}}
                    }
                  }
                }
              }
            }
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertEquals(1, spec.endpoints().size());
        assertNotNull(spec.endpoints().get(0).successResponse());
    }

    @Test
    void extractParametersSkipsNonArray() throws Exception {
        Path specFile = root.resolve("openapi.yaml");
        Files.writeString(specFile, """
            openapi: 3.0.1
            info: {title: T, version: '1'}
            paths:
              /x:
                get:
                  operationId: getX
                  parameters: "not-an-array"
                  responses:
                    '200':
                      description: ok
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertTrue(spec.endpoints().get(0).parameters().isEmpty());
    }

    @Test
    void extractSchemasSecurityGlobalSecuritySkipNonObjectNonArray() throws Exception {
        Path specFile = root.resolve("openapi.yaml");
        Files.writeString(specFile, """
            openapi: 3.0.1
            info: {title: T, version: '1'}
            paths: {}
            components:
              schemas: "bad"
              securitySchemes: "bad"
            security: "bad"
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertTrue(spec.schemas().isEmpty());
        assertTrue(spec.securitySchemes().isEmpty());
        assertTrue(spec.globalSecurityRequirements().isEmpty());
    }

    @Test
    void extractErrorResponsesSkipsNonObject() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {
              "openapi":"3.0.1","info":{"title":"T","version":"1"},
              "paths":{"/x":{"get":{"operationId":"g","responses":"bad"}}}
            }
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertTrue(spec.endpoints().get(0).errorResponses().isEmpty());
    }
}
