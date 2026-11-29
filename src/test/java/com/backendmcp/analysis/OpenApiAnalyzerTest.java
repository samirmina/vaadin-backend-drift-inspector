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

    @Test
    void shouldParseParametersSchemasSecurityAndResponses() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Rich API
              version: 2.0.0
            servers:
              - url: https://api.example.com
            paths:
              /items/{id}:
                get:
                  operationId: getItem
                  summary: Get item
                  description: desc
                  deprecated: true
                  tags: [items, public]
                  security:
                    - oauth2: [read]
                  parameters:
                    - name: id
                      in: path
                      required: true
                      description: id param
                      schema:
                        type: integer
                        format: int64
                        example: 7
                    - name: q
                      in: query
                      required: false
                      deprecated: true
                      allowEmptyValue: true
                      schema:
                        type: string
                        example: hi
                        properties:
                          nested:
                            type: string
                    - name: refParam
                      in: query
                      schema:
                        $ref: '#/components/schemas/RefType'
                  responses:
                    '200':
                      description: OK
                      headers:
                        X-Rate:
                          description: rate
                      content:
                        application/json:
                          schema:
                            $ref: '#/components/schemas/Item'
                          examples:
                            sample:
                              value: {id: 1}
                    '404':
                      description: Missing
                      content:
                        application/json:
                          schema:
                            type: object
                            format: f
                post:
                  operationId: create
                  responses:
                    '201':
                      description: Created
            components:
              schemas:
                Item:
                  type: object
                  title: Item
                  description: item desc
                  required: [id]
                  properties:
                    id:
                      type: integer
                    tags:
                      type: array
                      items:
                        type: string
                  xml:
                    name: item
                  nullable: true
                  deprecated: false
                  readOnly: false
                  writeOnly: false
                Enumed:
                  type: string
                  enum: [A, B]
                  default: A
                  example: A
                  discriminator:
                    propertyName: kind
                Composed:
                  allOf:
                    - type: object
                  anyOf:
                    - type: object
                  oneOf:
                    - type: object
              securitySchemes:
                oauth2:
                  type: oauth2
                  description: OAuth
                  flows:
                    implicit:
                      authorizationUrl: https://auth
                      scopes: {}
            security:
              - oauth2: []
            """;

        Path specFile = tempDir.resolve("rich.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.basePath()).isEqualTo("https://api.example.com");
        assertThat(spec.globalSecurityRequirements()).contains("oauth2");
        assertThat(spec.securitySchemes()).containsKey("oauth2");
        assertThat(spec.schemas()).containsKeys("Item", "Enumed", "Composed");

        OpenApiEndpoint get = spec.endpoints().stream().filter(e -> "GET".equals(e.httpMethod())).findFirst().orElseThrow();
        assertThat(get.operationId()).isEqualTo("getItem");
        assertThat(get.deprecated()).isTrue();
        assertThat(get.tags()).containsExactly("items", "public");
        assertThat(get.securityRequirements()).contains("oauth2");
        assertThat(get.parameters()).hasSize(3);
        assertThat(get.parameters().stream().anyMatch(p -> p.schemaRef() != null && !p.schemaRef().isEmpty())).isTrue();
        assertThat(get.errorResponses()).containsKey(404);
        assertThat(get.successResponse()).isNotNull();
        assertThat(get.successResponse().description()).isEqualTo("OK");
    }

    @Test
    void shouldAnalyzeByDirectoryAndHandleMissingSpec(@TempDir Path root) throws Exception {
        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec missing = analyzer.analyze(root, root.resolve("missing"));
        assertThat(missing.infoTitle()).isEqualTo("Unknown");

        Path specDir = root.resolve("specs");
        Files.createDirectories(specDir);
        Files.writeString(specDir.resolve("openapi-test.json"), """
                {"openapi":"3.0.0","info":{"title":"Dir API","version":"1.0.0"},"paths":{"/ping":{"get":{"responses":{"200":{"description":"ok"}}}}}}
                """);
        OpenApiSpec found = analyzer.analyze(root, specDir);
        assertThat(found.infoTitle()).isEqualTo("Dir API");
        assertThat(found.endpoints()).hasSize(1);
    }

    @Test
    void shouldHandleJsonContentAndEmptyPaths() throws IOException {
        Path specFile = tempDir.resolve("empty.json");
        Files.writeString(specFile, "{\"openapi\":\"3.0.0\",\"info\":{\"title\":\"E\",\"version\":\"1\"},\"paths\":{}}");
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(specFile);
        assertThat(spec.endpoints()).isEmpty();
        assertThat(spec.schemas()).isEmpty();
    }
}