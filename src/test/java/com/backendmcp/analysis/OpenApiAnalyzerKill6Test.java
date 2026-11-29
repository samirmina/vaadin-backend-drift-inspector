package com.backendmcp.analysis;

import com.backendmcp.model.OpenApiSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class OpenApiAnalyzerKill6Test {
    @TempDir Path root;

    @Test
    void extractEndpoints_returnsEmptyForNonObjectPaths() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},"paths":"not-object"}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertNotNull(spec.endpoints());
        assertTrue(spec.endpoints().isEmpty());
    }

    @Test
    void extractEndpoints_returnsEndpointsForObjectPaths() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},
             "paths":{"/x":{"get":{"operationId":"g","responses":{"200":{"description":"ok"}}}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertEquals(1, spec.endpoints().size());
        assertEquals("/x", spec.endpoints().get(0).path());
    }

    @Test
    void extractParameters_returnsEmptyForNonArray() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},
             "paths":{"/x":{"get":{"operationId":"g","parameters":{"bad":"x"},"responses":{"200":{"description":"ok"}}}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertTrue(spec.endpoints().get(0).parameters().isEmpty());
    }

    @Test
    void extractErrorResponses_returnsEmptyForNonObject() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},
             "paths":{"/x":{"get":{"operationId":"g","responses":["bad"]}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertTrue(spec.endpoints().get(0).errorResponses().isEmpty());
    }

    @Test
    void extractErrorResponses_extracts4xx() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},
             "paths":{"/x":{"get":{"operationId":"g","responses":{"200":{"description":"ok"},"404":{"description":"nf"}}}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertEquals(1, spec.endpoints().get(0).errorResponses().size());
        assertTrue(spec.endpoints().get(0).errorResponses().containsKey(404));
    }

    @Test
    void extractSchemas_returnsEmptyForNonObject() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},"paths":{},"components":{"schemas":[]}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertTrue(spec.schemas().isEmpty());
    }

    @Test
    void extractSchemas_extractsObject() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},"paths":{},
             "components":{"schemas":{"User":{"type":"object","properties":{"id":{"type":"string"}}}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertEquals(1, spec.schemas().size());
        assertTrue(spec.schemas().containsKey("User"));
    }

    @Test
    void extractSecuritySchemes_returnsEmptyForNonObject() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},"paths":{},"components":{"securitySchemes":[]}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertTrue(spec.securitySchemes().isEmpty());
    }

    @Test
    void extractSecuritySchemes_extractsObject() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},"paths":{},
             "components":{"securitySchemes":{"bearerAuth":{"type":"http","scheme":"bearer"}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertEquals(1, spec.securitySchemes().size());
        assertTrue(spec.securitySchemes().containsKey("bearerAuth"));
    }

    @Test
    void extractGlobalSecurity_returnsEmptyForNonArrayAndExtractsArray() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},"paths":{},"security":{"bad":"x"}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertTrue(spec.globalSecurityRequirements().isEmpty());

        Path specFile2 = root.resolve("openapi2.json");
        Files.writeString(specFile2, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},"paths":{},"security":[{"bearerAuth":[]}]}
            """);
        OpenApiSpec spec2 = new OpenApiAnalyzer().analyze(specFile2);
        assertEquals(List.of("bearerAuth"), spec2.globalSecurityRequirements());
    }

    @Test
    void extractParameters_extractsRealParameter() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},
             "paths":{"/x":{"get":{"operationId":"g","parameters":[{"name":"q","in":"query","required":true,"schema":{"type":"string"}}],"responses":{"200":{"description":"ok"}}}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertEquals(1, spec.endpoints().get(0).parameters().size());
        assertEquals("q", spec.endpoints().get(0).parameters().get(0).name());
    }

    @Test
    void extractSuccessResponse_fallsBackToFirstWhenNo2xx() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},
             "paths":{"/x":{"get":{"operationId":"g","responses":{"404":{"description":"nf"}}}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertNotNull(spec.endpoints().get(0).successResponse());
        assertEquals("nf", spec.endpoints().get(0).successResponse().description());
    }

    @Test
    void extractSuccessResponse_fallbackUsesFirstResponseObject() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},
             "paths":{"/x":{"get":{"operationId":"g","responses":{"default":{"description":"def"}}}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertEquals("def", spec.endpoints().get(0).successResponse().description());
        assertNotNull(spec.endpoints().get(0).successResponse());
    }


    @Test
    void findSpecFiles_skipsNonOpenApiJsonYaml() throws Exception {
        Files.writeString(root.resolve("notes.json"), "{}");
        Files.writeString(root.resolve("openapi.json"), """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},"paths":{"/x":{"get":{"operationId":"g","responses":{"200":{"description":"ok"}}}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(root, root);
        assertEquals(1, spec.endpoints().size());
        assertEquals("/x", spec.endpoints().get(0).path());
    }

    @Test
    void findSpecFiles_ignoresNonMatchingYamlAndAcceptsSwaggerYaml() throws Exception {
        Files.writeString(root.resolve("config.yaml"), "a: b");
        Files.writeString(root.resolve("swagger-service.yml"), """
            openapi: 3.0.1
            info:
              title: T
              version: "1"
            paths:
              /ok:
                get:
                  operationId: g
                  responses:
                    "200":
                      description: ok
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(root, root);
        assertEquals(1, spec.endpoints().size());
        assertEquals("/ok", spec.endpoints().get(0).path());
    }

    @Test
    void extractGlobalSecurity_returnsEmptyForNonArray() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},"paths":{},"security":{"bad":"x"}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertTrue(spec.globalSecurityRequirements().isEmpty());
    }

    @Test
    void extractSuccessResponse_fallsBackWhenNo2xx() throws Exception {
        Path specFile = root.resolve("openapi.json");
        Files.writeString(specFile, """
            {"openapi":"3.0.1","info":{"title":"T","version":"1"},
             "paths":{"/x":{"get":{"operationId":"g","responses":{"default":{"description":"d","content":{"text/plain":{"schema":{"type":"string"}}}}}}}}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertNotNull(spec.endpoints().get(0).successResponse());
        assertEquals("d", spec.endpoints().get(0).successResponse().description());
    }

    @Test
    void findSpecFiles_matchesSwaggerAndApiDocs() throws Exception {
        Files.writeString(root.resolve("swagger-test.json"), """
            {"openapi":"3.0.1","info":{"title":"Swagger","version":"1"},"paths":{}}
            """);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(root, root);
        assertEquals("Swagger", spec.infoTitle());
    }
}
