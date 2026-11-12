package com.backendmcp.analysis;

import com.backendmcp.model.*;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class OpenApiAnalyzerTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldParseBasicOpenApiSpec() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            servers:
              - url: http://localhost:8080/api
            paths:
              /users:
                get:
                  operationId: getUsers
                  summary: Get all users
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: array
                            items:
                              $ref: '#/components/schemas/User'
            components:
              schemas:
                User:
                  type: object
                  properties:
                    id:
                      type: integer
                    name:
                      type: string
              securitySchemes:
                bearerAuth:
                  type: http
                  scheme: bearer
                  bearerFormat: JWT
            security:
              - bearerAuth: []
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.openApiVersion()).isEqualTo("3.0.0");
        assertThat(spec.infoTitle()).isEqualTo("Test API");
        assertThat(spec.infoVersion()).isEqualTo("1.0.0");
        assertThat(spec.basePath()).isEqualTo("http://localhost:8080/api");
        assertThat(spec.endpoints()).hasSize(1);
        
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.path()).isEqualTo("/users");
        assertThat(endpoint.httpMethod()).isEqualTo("GET");
        assertThat(endpoint.operationId()).isEqualTo("getUsers");
        assertThat(endpoint.summary()).isEqualTo("Get all users");
        assertThat(endpoint.tags()).isEmpty();
        assertThat(endpoint.deprecated()).isFalse();
        
        assertThat(spec.schemas()).containsKey("User");
        assertThat(spec.securitySchemes()).containsKey("bearerAuth");
        assertThat(spec.globalSecurityRequirements()).contains("bearerAuth");
    }

    @Test
    void shouldParseMultipleEndpointsWithParameters() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users/{id}:
                get:
                  operationId: getUserById
                  parameters:
                    - name: id
                      in: path
                      required: true
                      schema:
                        type: integer
                        format: int64
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            $ref: '#/components/schemas/User'
                    '404':
                      description: Not found
              /users:
                post:
                  operationId: createUser
                  requestBody:
                    required: true
                    content:
                      application/json:
                        schema:
                          $ref: '#/components/schemas/UserRequest'
                  responses:
                    '201':
                      description: Created
            components:
              schemas:
                User:
                  type: object
                  properties:
                    id:
                      type: integer
                    name:
                      type: string
                UserRequest:
                  type: object
                  properties:
                    name:
                      type: string
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(2);
        
        // Check GET /users/{id}
        OpenApiEndpoint getEndpoint = spec.endpoints().stream()
            .filter(e -> "GET".equals(e.httpMethod()))
            .findFirst().orElseThrow();
        assertThat(getEndpoint.path()).isEqualTo("/users/{id}");
        assertThat(getEndpoint.parameters()).hasSize(1);
        assertThat(getEndpoint.parameters().get(0).name()).isEqualTo("id");
        assertThat(getEndpoint.parameters().get(0).in()).isEqualTo("path");
        assertThat(getEndpoint.parameters().get(0).required()).isTrue();
        assertThat(getEndpoint.errorResponses()).containsKey(404);
        
        // Check POST /users
        OpenApiEndpoint postEndpoint = spec.endpoints().stream()
            .filter(e -> "POST".equals(e.httpMethod()))
            .findFirst().orElseThrow();
        assertThat(postEndpoint.path()).isEqualTo("/users");
    }

    @Test
    void shouldParseJsonSpec() throws IOException {
        String jsonContent = """
            {
              "openapi": "3.0.0",
              "info": {
                "title": "JSON API",
                "version": "2.0.0"
              },
              "paths": {
                "/health": {
                  "get": {
                    "operationId": "healthCheck",
                    "responses": {
                      "200": {
                        "description": "OK"
                      }
                    }
                  }
                }
              }
            }
            """;

        Path specFile = tempDir.resolve("openapi.json");
        Files.writeString(specFile, jsonContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.openApiVersion()).isEqualTo("3.0.0");
        assertThat(spec.infoTitle()).isEqualTo("JSON API");
        assertThat(spec.infoVersion()).isEqualTo("2.0.0");
        assertThat(spec.endpoints()).hasSize(1);
        assertThat(spec.endpoints().get(0).path()).isEqualTo("/health");
    }

    @Test
    void shouldHandleMissingOptionalFields() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Minimal API
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.infoVersion()).isEqualTo("1.0.0");
        assertThat(spec.basePath()).isEqualTo("");
        assertThat(spec.endpoints()).hasSize(1);
        assertThat(spec.endpoints().get(0).operationId()).isEqualTo("");
        assertThat(spec.endpoints().get(0).summary()).isEqualTo("");
        assertThat(spec.endpoints().get(0).successResponse().description()).isEqualTo("OK");
    }

    @Test
    void shouldParseAllHttpMethods() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /resource:
                get:
                  operationId: getResource
                  responses:
                    '200':
                      description: OK
                post:
                  operationId: createResource
                  responses:
                    '201':
                      description: Created
                put:
                  operationId: updateResource
                  responses:
                    '200':
                      description: Updated
                delete:
                  operationId: deleteResource
                  responses:
                    '204':
                      description: No Content
                patch:
                  operationId: patchResource
                  responses:
                    '200':
                      description: Patched
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(5);
        assertThat(spec.endpoints()).extracting(OpenApiEndpoint::httpMethod)
            .containsExactlyInAnyOrder("GET", "POST", "PUT", "DELETE", "PATCH");
    }
}