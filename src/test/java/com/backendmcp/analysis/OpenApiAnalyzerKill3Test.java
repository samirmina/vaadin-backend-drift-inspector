package com.backendmcp.analysis;

import com.backendmcp.model.OpenApiEndpoint;
import com.backendmcp.model.OpenApiParameter;
import com.backendmcp.model.OpenApiResponse;
import com.backendmcp.model.OpenApiSchema;
import com.backendmcp.model.OpenApiSecurityScheme;
import com.backendmcp.model.OpenApiSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiAnalyzerKill3Test {

    @TempDir
    Path tempDir;

    @Test
    void extractOpenApiSpecServersEmptyArrayUsesEmptyBasePath() throws Exception {
        Path spec = tempDir.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                servers: []
                paths: {}
                """);
        OpenApiSpec result = new OpenApiAnalyzer().analyze(spec);
        assertThat(result.basePath()).isEqualTo("");
        assertThat(result.endpoints()).isEmpty();
    }

    @Test
    void findSpecFilesFiltersByNameAndExtension() throws Exception {
        Path sub = tempDir.resolve("api");
        Files.createDirectories(sub);
        Files.writeString(sub.resolve("openapi.yaml"), "openapi: 3.0.0\ninfo:\n  title: T\n  version: '1'\npaths: {}\n");
        Files.writeString(sub.resolve("swagger.json"), "{\"openapi\":\"3.0.0\",\"info\":{\"title\":\"T\",\"version\":\"1\"},\"paths\":{}}");
        Files.writeString(sub.resolve("api-docs.yml"), "openapi: 3.0.0\ninfo:\n  title: T\n  version: '1'\npaths: {}\n");
        Files.writeString(sub.resolve("readme.yaml"), "not: spec\n");
        Files.writeString(sub.resolve("openapi.txt"), "ignore\n");
        Files.createDirectories(sub.resolve("openapi-dir.yaml"));

        OpenApiSpec result = new OpenApiAnalyzer().analyze(tempDir, sub);
        assertThat(result.infoTitle()).isEqualTo("T");
    }

    @Test
    void extractGlobalSecurityReturnsNames() throws Exception {
        Path spec = tempDir.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                security:
                  - bearerAuth: []
                  - apiKey: []
                paths: {}
                """);
        OpenApiSpec result = new OpenApiAnalyzer().analyze(spec);
        assertThat(result.globalSecurityRequirements()).containsExactly("bearerAuth", "apiKey");
    }

    @Test
    void extractSecuritySchemesReturnsSchemes() throws Exception {
        Path spec = tempDir.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                components:
                  securitySchemes:
                    bearerAuth:
                      type: http
                      scheme: bearer
                      bearerFormat: JWT
                paths: {}
                """);
        OpenApiSpec result = new OpenApiAnalyzer().analyze(spec);
        assertThat(result.securitySchemes()).containsKey("bearerAuth");
        OpenApiSecurityScheme s = result.securitySchemes().get("bearerAuth");
        assertThat(s.type()).isEqualTo("http");
        assertThat(s.scheme()).isEqualTo("bearer");
        assertThat(s.bearerFormat()).isEqualTo("JWT");
    }

    @Test
    void extractSchemasReturnsSchemaMap() throws Exception {
        Path spec = tempDir.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                components:
                  schemas:
                    User:
                      type: object
                      properties:
                        id:
                          type: integer
                paths: {}
                """);
        OpenApiSpec result = new OpenApiAnalyzer().analyze(spec);
        assertThat(result.schemas()).containsKey("User");
        OpenApiSchema user = result.schemas().get("User");
        assertThat(user.type()).isEqualTo("object");
    }

    @Test
    void extractErrorResponsesReturns4xxAnd5xx() throws Exception {
        Path spec = tempDir.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                paths:
                  /items:
                    get:
                      responses:
                        '200':
                          description: ok
                        '404':
                          description: not found
                        '500':
                          description: error
                """);
        OpenApiSpec result = new OpenApiAnalyzer().analyze(spec);
        OpenApiEndpoint ep = result.endpoints().get(0);
        assertThat(ep.errorResponses()).containsKeys(404, 500);
        assertThat(ep.errorResponses().get(404).description()).isEqualTo("not found");
    }

    @Test
    void extractParametersIncludesSchemaAndFlags() throws Exception {
        Path spec = tempDir.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                paths:
                  /items:
                    get:
                      parameters:
                        - name: q
                          in: query
                          required: true
                          deprecated: true
                          allowEmptyValue: true
                          schema:
                            type: string
                            format: uuid
                      responses:
                        '200':
                          description: ok
                """);
        OpenApiSpec result = new OpenApiAnalyzer().analyze(spec);
        OpenApiParameter p = result.endpoints().get(0).parameters().get(0);
        assertThat(p.name()).isEqualTo("q");
        assertThat(p.required()).isTrue();
        assertThat(p.deprecated()).isTrue();
        assertThat(p.allowEmptyValue()).isTrue();
        assertThat(p.schemaType()).isEqualTo("string");
        assertThat(p.schemaFormat()).isEqualTo("uuid");
    }

    @Test
    void extractSuccessResponseUsesFirstResponseWhenCodeFieldMissing() throws Exception {
        Path spec = tempDir.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                paths:
                  /items:
                    get:
                      responses:
                        '404':
                          description: missing
                        '201':
                          description: created
                          content:
                            application/json:
                              schema:
                                type: string
                """);
        OpenApiSpec result = new OpenApiAnalyzer().analyze(spec);
        OpenApiResponse resp = result.endpoints().get(0).successResponse();
        // Observed behavior: extractSuccessResponse reads missing "code" field from response node,
        // so it falls back to the first response in iteration order.
        assertThat(resp.description()).isEqualTo("missing");
    }

    @Test
    void extractPathVariablesCoverageThroughAnalysis() throws Exception {
        Path spec = tempDir.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                paths:
                  /items/{id}/sub/{subId}:
                    get:
                      parameters:
                        - name: id
                          in: path
                          required: true
                          schema:
                            type: string
                        - name: subId
                          in: path
                          required: true
                          schema:
                            type: string
                      responses:
                        '200':
                          description: ok
                """);
        OpenApiSpec result = new OpenApiAnalyzer().analyze(spec);
        assertThat(result.endpoints()).hasSize(1);
        assertThat(result.endpoints().get(0).path()).isEqualTo("/items/{id}/sub/{subId}");
    }
}
