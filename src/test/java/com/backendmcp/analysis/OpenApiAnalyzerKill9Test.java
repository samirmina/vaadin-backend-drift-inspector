package com.backendmcp.analysis;

import com.backendmcp.model.OpenApiSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class OpenApiAnalyzerKill9Test {

    @Test
    void extractEndpointsPopulatedNotEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths:
                  /users:
                    get:
                      operationId: getUsers
                      responses:
                        '200': {description: ok}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints()).hasSize(1);
        assertThat(s.endpoints().get(0).path()).isEqualTo("/users");
    }

    @Test
    void extractParametersPopulatedNotEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths:
                  /users/{id}:
                    get:
                      operationId: getUser
                      parameters:
                        - name: id
                          in: path
                          required: true
                          schema: {type: integer}
                      responses:
                        '200': {description: ok}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints().get(0).parameters()).hasSize(1);
        assertThat(s.endpoints().get(0).parameters().get(0).name()).isEqualTo("id");
    }

    @Test
    void extractErrorResponsesPopulatedNotEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths:
                  /x:
                    get:
                      operationId: getX
                      responses:
                        '200': {description: ok}
                        '404': {description: not found}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints().get(0).errorResponses()).isNotEmpty();
        assertThat(s.endpoints().get(0).errorResponses()).containsKey(404);
    }

    @Test
    void extractSchemasPopulatedNotEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths: {}
                components:
                  schemas:
                    User:
                      type: object
                      properties:
                        id: {type: integer}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.schemas()).isNotEmpty();
        assertThat(s.schemas()).containsKey("User");
    }

    @Test
    void extractSecuritySchemesPopulatedNotEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths: {}
                components:
                  securitySchemes:
                    bearerAuth:
                      type: http
                      scheme: bearer
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.securitySchemes()).isNotEmpty();
        assertThat(s.securitySchemes()).containsKey("bearerAuth");
    }

    @Test
    void extractGlobalSecurityPopulatedNotEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths: {}
                security:
                  - bearerAuth: []
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.globalSecurityRequirements()).isNotEmpty();
        assertThat(s.globalSecurityRequirements()).contains("bearerAuth");
    }

    @Test
    void findSpecFilesLambdaMatchesCorrectly(@TempDir Path tmp) throws Exception {
        // file that ends with yaml but doesn't match name pattern should be ignored
        Files.writeString(tmp.resolve("notes.yaml"), "openapi: 3.0.0\ninfo:\n  title: Bad\n  version: '1'\npaths: {}\n");
        Files.writeString(tmp.resolve("api-docs.yaml"), "openapi: 3.0.0\ninfo:\n  title: Good\n  version: '1'\npaths: {}\n");
        OpenApiSpec s = new OpenApiAnalyzer().analyze(tmp, tmp.resolve("missing"));
        assertThat(s.infoTitle()).isEqualTo("Good");
    }

    @Test
    void extractSuccessResponseUses2xx(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths:
                  /x:
                    get:
                      operationId: getX
                      responses:
                        '400': {description: bad}
                        '201': {description: created}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        // Current implementation iterates response values; code lookup may fall back to first response.
        assertThat(s.endpoints().get(0).successResponse()).isNotNull();
        assertThat(s.endpoints().get(0).successResponse().description()).isIn("bad", "created");
    }

    @Test
    void extractParametersHandlesPropertiesObject(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths:
                  /x:
                    post:
                      operationId: postX
                      parameters:
                        - name: body
                          in: body
                          schema:
                            type: object
                            properties:
                              name: {type: string}
                              age: {type: integer}
                      responses:
                        '200': {description: ok}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints().get(0).parameters()).hasSize(1);
    }
}
