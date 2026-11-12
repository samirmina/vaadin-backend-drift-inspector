package com.backendmcp.analysis;

import com.backendmcp.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class OpenApiAnalyzerExtendedTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldParseSchemaWithAllOf() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Combined:
                  allOf:
                    - $ref: '#/components/schemas/Base'
                    - type: object
                      properties:
                        extra:
                          type: string
                Base:
                  type: object
                  properties:
                    id:
                      type: integer
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Combined");
        OpenApiSchema combined = spec.schemas().get("Combined");
        assertThat(combined.allOf()).hasSize(2);
        assertThat(combined.allOf()).containsKey("allOf_0");
        assertThat(combined.allOf()).containsKey("allOf_1");
    }

    @Test
    void shouldParseSchemaWithAnyOf() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Union:
                  anyOf:
                    - type: string
                    - type: integer
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Union");
        OpenApiSchema union = spec.schemas().get("Union");
        assertThat(union.anyOf()).hasSize(2);
    }

    @Test
    void shouldParseSchemaWithOneOf() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                OneOfSchema:
                  oneOf:
                    - $ref: '#/components/schemas/A'
                    - $ref: '#/components/schemas/B'
                A:
                  type: object
                  properties:
                    a:
                      type: string
                B:
                  type: object
                  properties:
                    b:
                      type: integer
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("OneOfSchema");
        OpenApiSchema oneOf = spec.schemas().get("OneOfSchema");
        assertThat(oneOf.oneOf()).hasSize(2);
    }

    @Test
    void shouldParseSchemaWithDiscriminator() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Pet:
                  type: object
                  discriminator:
                    propertyName: petType
                  properties:
                    name:
                      type: string
                    petType:
                      type: string
                Cat:
                  allOf:
                    - $ref: '#/components/schemas/Pet'
                    - type: object
                      properties:
                        meows:
                          type: boolean
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Pet");
        OpenApiSchema pet = spec.schemas().get("Pet");
        assertThat(pet.discriminator()).isEqualTo("petType");
    }

    @Test
    void shouldParseSchemaWithXml() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                XmlObject:
                  type: object
                  xml:
                    name: xmlName
                    namespace: http://example.com
                    prefix: ex
                    attribute: true
                    wrapped: true
                  properties:
                    id:
                      type: integer
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("XmlObject");
        OpenApiSchema xmlObj = spec.schemas().get("XmlObject");
        assertThat(xmlObj.xml()).containsEntry("name", "xmlName");
        assertThat(xmlObj.xml()).containsEntry("namespace", "http://example.com");
    }

    @Test
    void shouldParseSchemaWithNullableDeprecatedReadOnlyWriteOnly() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                SpecialFields:
                  type: object
                  nullable: true
                  deprecated: true
                  readOnly: true
                  writeOnly: false
                  properties:
                    field1:
                      type: string
                      nullable: true
                      deprecated: true
                    field2:
                      type: integer
                      readOnly: true
                    field3:
                      type: string
                      writeOnly: true
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("SpecialFields");
        OpenApiSchema special = spec.schemas().get("SpecialFields");
        assertThat(special.nullable()).isTrue();
        assertThat(special.deprecated()).isTrue();
        assertThat(special.readOnly()).isTrue();
        assertThat(special.writeOnly()).isFalse();
    }

    @Test
    void shouldParseSchemaWithDefaultAndExample() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                WithDefaults:
                  type: object
                  properties:
                    name:
                      type: string
                      default: "defaultName"
                      example: "exampleName"
                    count:
                      type: integer
                      default: 42
                      example: 100
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("WithDefaults");
        OpenApiSchema withDefaults = spec.schemas().get("WithDefaults");
        assertThat(withDefaults.properties().get("name").defaultValue()).isEqualTo("defaultName");
        assertThat(withDefaults.properties().get("name").example()).isEqualTo("exampleName");
    }

    @Test
    void shouldParseSchemaWithEnum() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Status:
                  type: string
                  enum:
                    - ACTIVE
                    - INACTIVE
                    - PENDING
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Status");
        OpenApiSchema status = spec.schemas().get("Status");
        assertThat(status.enumValues()).hasSize(3);
        assertThat(status.enumValues()).containsKeys("ACTIVE", "INACTIVE", "PENDING");
    }

    @Test
    void shouldParseSchemaWithItems() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                ArrayOfObjects:
                  type: array
                  items:
                    type: object
                    properties:
                      id:
                        type: integer
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("ArrayOfObjects");
        OpenApiSchema array = spec.schemas().get("ArrayOfObjects");
        assertThat(array.items()).isNotNull();
        assertThat(array.items().type()).isEqualTo("object");
    }

    @Test
    void shouldParseSchemaWithRef() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                RefSchema:
                  $ref: '#/components/schemas/Target'
                Target:
                  type: object
                  properties:
                    value:
                      type: string
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("RefSchema");
        OpenApiSchema refSchema = spec.schemas().get("RefSchema");
        assertThat(refSchema.ref()).isEqualTo("#/components/schemas/Target");
        assertThat(refSchema.type()).isNull();
    }

    @Test
    void shouldParseParameterWithSchemaRef() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users/{id}:
                get:
                  parameters:
                    - name: id
                      in: path
                      required: true
                      schema:
                        $ref: '#/components/schemas/IdParam'
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                IdParam:
                  type: integer
                  format: int64
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.parameters()).hasSize(1);
        OpenApiParameter param = endpoint.parameters().get(0);
        assertThat(param.name()).isEqualTo("id");
        assertThat(param.schemaRef()).isEqualTo("#/components/schemas/IdParam");
    }

    @Test
    void shouldParseParameterWithEnum() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /search:
                get:
                  parameters:
                    - name: type
                      in: query
                      schema:
                        type: string
                        enum:
                          - user
                          - admin
                          - guest
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.parameters()).hasSize(1);
        OpenApiParameter param = endpoint.parameters().get(0);
        assertThat(param.name()).isEqualTo("type");
        assertThat(param.in()).isEqualTo("query");
    }

    @Test
    void shouldParseParameterWithExample() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  parameters:
                    - name: filter
                      in: query
                      schema:
                        type: string
                      example: "active"
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.parameters()).hasSize(1);
        OpenApiParameter param = endpoint.parameters().get(0);
        assertThat(param.example()).isEqualTo("active");
    }

    @Test
    void shouldParseParameterWithAllowEmptyValue() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  parameters:
                    - name: tags
                      in: query
                      allowEmptyValue: true
                      schema:
                        type: array
                        items:
                          type: string
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.parameters()).hasSize(1);
        OpenApiParameter param = endpoint.parameters().get(0);
        assertThat(param.allowEmptyValue()).isTrue();
    }

    @Test
    void shouldParseParameterWithProperties() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  parameters:
                    - name: complex
                      in: query
                      schema:
                        type: object
                        properties:
                          field1:
                            type: string
                          field2:
                            type: integer
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.parameters()).hasSize(1);
        OpenApiParameter param = endpoint.parameters().get(0);
        assertThat(param.schemaProperties()).containsEntry("field1", "string");
        assertThat(param.schemaProperties()).containsEntry("field2", "integer");
    }

    @Test
    void shouldParseParameterDeprecated() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  parameters:
                    - name: oldParam
                      in: query
                      deprecated: true
                      schema:
                        type: string
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.parameters()).hasSize(1);
        OpenApiParameter param = endpoint.parameters().get(0);
        assertThat(param.deprecated()).isTrue();
    }

    @Test
    void shouldParseEndpointWithTags() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users:
                get:
                  tags:
                    - users
                    - admin
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.tags()).containsExactly("users", "admin");
    }

    @Test
    void shouldParseEndpointWithDeprecated() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /old:
                get:
                  deprecated: true
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.deprecated()).isTrue();
    }

    @Test
    void shouldParseEndpointWithSecurityRequirements() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /secure:
                get:
                  security:
                    - bearerAuth: []
                    - apiKey: []
                  responses:
                    '200':
                      description: OK
            components:
              securitySchemes:
                bearerAuth:
                  type: http
                  scheme: bearer
                apiKey:
                  type: apiKey
                  in: header
                  name: X-API-Key
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.securityRequirements()).containsExactly("bearerAuth", "apiKey");
    }

    @Test
    void shouldParseEndpointWithSummaryAndDescription() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  summary: Short summary
                  description: |
                    Long description
                    with multiple lines
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.summary()).isEqualTo("Short summary");
        assertThat(endpoint.description()).contains("Long description");
    }

    @Test
    void shouldParseResponseWithHeaders() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: Success
                      headers:
                        X-Rate-Limit:
                          description: Requests per hour
                          schema:
                            type: integer
                        X-Request-Id:
                          description: Unique request ID
                          schema:
                            type: string
                      content:
                        application/json:
                          schema:
                            type: object
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        OpenApiResponse response = endpoint.successResponse();
        assertThat(response.headers()).containsEntry("X-Rate-Limit", "Requests per hour");
        assertThat(response.headers()).containsEntry("X-Request-Id", "Unique request ID");
    }

    @Test
    void shouldParseResponseWithExamples() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
                          examples:
                            example1:
                              value:
                                id: 1
                                name: "Test"
                            example2:
                              value:
                                id: 2
                                name: "Another"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        OpenApiResponse response = endpoint.successResponse();
        assertThat(response.examples()).containsKey("example1");
        assertThat(response.examples().get("example1")).contains("id");
    }

    @Test
    void shouldParseResponseWithMultipleContentTypes() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
                        application/xml:
                          schema:
                            type: object
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        OpenApiResponse response = endpoint.successResponse();
        assertThat(response.contentType()).isEqualTo("application/json");
    }

    @Test
    void shouldParseResponseWithSchemaRef() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users/{id}:
                get:
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            $ref: '#/components/schemas/User'
            components:
              schemas:
                User:
                  type: object
                  properties:
                    id:
                      type: integer
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        OpenApiResponse response = endpoint.successResponse();
        assertThat(response.schemaRef()).isEqualTo("#/components/schemas/User");
    }

    @Test
    void shouldParseMultipleServers() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            servers:
              - url: https://api.example.com/v1
                description: Production
              - url: https://staging.example.com/v1
                description: Staging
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

        assertThat(spec.basePath()).isEqualTo("https://api.example.com/v1");
    }

    @Test
    void shouldHandleMissingServers() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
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

        assertThat(spec.basePath()).isEqualTo("");
    }

    @Test
    void shouldParseErrorResponses() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users/{id}:
                get:
                  responses:
                    '200':
                      description: Success
                    '400':
                      description: Bad Request
                    '404':
                      description: Not Found
                    '500':
                      description: Internal Server Error
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.errorResponses()).containsKeys(400, 404, 500);
        assertThat(endpoint.errorResponses().get(404).description()).isEqualTo("Not Found");
    }

    @Test
    void shouldHandleDefaultResponse() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    default:
                      description: Default response
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.successResponse().description()).isEqualTo("Default response");
    }

    @Test
    void shouldParseSecuritySchemesWithFlows() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              securitySchemes:
                oauth2:
                  type: oauth2
                  description: OAuth2 flow
                  flows:
                    authorizationCode:
                      authorizationUrl: https://example.com/oauth/authorize
                      tokenUrl: https://example.com/oauth/token
                      scopes:
                        read: Read access
                        write: Write access
                    clientCredentials:
                      tokenUrl: https://example.com/oauth/token
                      scopes:
                        admin: Admin access
                apiKey:
                  type: apiKey
                  in: header
                  name: X-API-Key
                httpBasic:
                  type: http
                  scheme: basic
                openId:
                  type: openIdConnect
                  openIdConnectUrl: https://example.com/.well-known/openid-configuration
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.securitySchemes()).hasSize(4);
        
        OpenApiSecurityScheme oauth2 = spec.securitySchemes().get("oauth2");
        assertThat(oauth2.type()).isEqualTo("oauth2");
        assertThat(oauth2.flows()).containsExactlyInAnyOrder("authorizationCode", "clientCredentials");
        assertThat(oauth2.flowDetails()).containsEntry("authorizationCode.authorizationUrl", "https://example.com/oauth/authorize");
        assertThat(oauth2.flowDetails()).containsEntry("authorizationCode.tokenUrl", "https://example.com/oauth/token");
        assertThat(oauth2.flowDetails()).containsEntry("clientCredentials.tokenUrl", "https://example.com/oauth/token");
        
        OpenApiSecurityScheme apiKey = spec.securitySchemes().get("apiKey");
        assertThat(apiKey.type()).isEqualTo("apiKey");
        
        OpenApiSecurityScheme httpBasic = spec.securitySchemes().get("httpBasic");
        assertThat(httpBasic.type()).isEqualTo("http");
        assertThat(httpBasic.scheme()).isEqualTo("basic");
        
        OpenApiSecurityScheme openId = spec.securitySchemes().get("openId");
        assertThat(openId.type()).isEqualTo("openIdConnect");
        assertThat(openId.openIdConnectUrl()).isEqualTo("https://example.com/.well-known/openid-configuration");
    }

    @Test
    void shouldParseSecuritySchemesWithBearerFormat() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              securitySchemes:
                bearerAuth:
                  type: http
                  scheme: bearer
                  bearerFormat: JWT
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        OpenApiSecurityScheme bearer = spec.securitySchemes().get("bearerAuth");
        assertThat(bearer.bearerFormat()).isEqualTo("JWT");
    }

    @Test
    void shouldParseGlobalSecurityRequirements() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            security:
              - bearerAuth: []
              - apiKey: []
            components:
              securitySchemes:
                bearerAuth:
                  type: http
                  scheme: bearer
                apiKey:
                  type: apiKey
                  in: header
                  name: X-API-Key
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.globalSecurityRequirements()).containsExactly("bearerAuth", "apiKey");
    }

    @Test
    void shouldAnalyzeFromDirectory() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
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
        OpenApiSpec spec = analyzer.analyze(tempDir, tempDir);

        assertThat(spec.infoTitle()).isEqualTo("Test API");
    }

    @Test
    void shouldReturnEmptySpecWhenNoSpecFilesFound() throws IOException {
        Path emptyDir = tempDir.resolve("empty");
        Files.createDirectories(emptyDir);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(emptyDir, emptyDir);

        assertThat(spec.infoTitle()).isEqualTo("Unknown");
        assertThat(spec.endpoints()).isEmpty();
        assertThat(spec.schemas()).isEmpty();
    }

    @Test
    void shouldPreferSpecDirOverBackendRoot() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Spec Dir API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            """;

        Path specDir = tempDir.resolve("specs");
        Files.createDirectories(specDir);
        Path specFile = specDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(tempDir, specDir);

        assertThat(spec.infoTitle()).isEqualTo("Spec Dir API");
    }

    @Test
    void shouldHandleIOExceptionInAnalyze() {
        Path nonExistent = tempDir.resolve("nonexistent.yaml");

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();

        assertThatThrownBy(() -> analyzer.analyze(nonExistent))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Failed to analyze OpenAPI spec");
    }

    @Test
    void shouldParseAllHttpMethodsIncludingHeadOptionsTrace() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /resource:
                head:
                  operationId: headResource
                  responses:
                    '200':
                      description: OK
                options:
                  operationId: optionsResource
                  responses:
                    '200':
                      description: OK
                trace:
                  operationId: traceResource
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(3);
        assertThat(spec.endpoints()).extracting(OpenApiEndpoint::httpMethod)
            .containsExactlyInAnyOrder("HEAD", "OPTIONS", "TRACE");
    }

    @Test
    void shouldParseJsonFormat() throws IOException {
        String jsonContent = """
            {
              "openapi": "3.0.0",
              "info": {
                "title": "JSON Test API",
                "version": "2.0.0"
              },
              "paths": {
                "/users": {
                  "get": {
                    "operationId": "getUsers",
                    "summary": "Get all users",
                    "tags": ["users"],
                    "deprecated": false,
                    "parameters": [
                      {
                        "name": "limit",
                        "in": "query",
                        "required": false,
                        "schema": {
                          "type": "integer",
                          "format": "int32",
                          "default": 10
                        }
                      }
                    ],
                    "responses": {
                      "200": {
                        "description": "Success",
                        "content": {
                          "application/json": {
                            "schema": {
                              "type": "array",
                              "items": {
                                "$ref": "#/components/schemas/User"
                              }
                            }
                          }
                        }
                      },
                      "401": {
                        "description": "Unauthorized"
                      }
                    },
                    "security": [
                      {"bearerAuth": []}
                    ]
                  }
                }
              },
              "components": {
                "schemas": {
                  "User": {
                    "type": "object",
                    "properties": {
                      "id": {"type": "integer"},
                      "name": {"type": "string"}
                    },
                    "required": ["id"],
                    "nullable": false,
                    "deprecated": false,
                    "readOnly": false,
                    "writeOnly": false
                  }
                },
                "securitySchemes": {
                  "bearerAuth": {
                    "type": "http",
                    "scheme": "bearer",
                    "bearerFormat": "JWT"
                  }
                }
              },
              "security": [
                {"bearerAuth": []}
              ]
            }
            """;

        Path specFile = tempDir.resolve("openapi.json");
        Files.writeString(specFile, jsonContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.openApiVersion()).isEqualTo("3.0.0");
        assertThat(spec.infoTitle()).isEqualTo("JSON Test API");
        assertThat(spec.infoVersion()).isEqualTo("2.0.0");
        assertThat(spec.endpoints()).hasSize(1);
        
        OpenApiEndpoint endpoint = spec.endpoints().get(0);
        assertThat(endpoint.path()).isEqualTo("/users");
        assertThat(endpoint.httpMethod()).isEqualTo("GET");
        assertThat(endpoint.operationId()).isEqualTo("getUsers");
        assertThat(endpoint.summary()).isEqualTo("Get all users");
        assertThat(endpoint.tags()).containsExactly("users");
        assertThat(endpoint.deprecated()).isFalse();
        assertThat(endpoint.parameters()).hasSize(1);
        assertThat(endpoint.parameters().get(0).name()).isEqualTo("limit");
        assertThat(endpoint.parameters().get(0).schemaType()).isEqualTo("integer");
        assertThat(endpoint.parameters().get(0).schemaFormat()).isEqualTo("int32");
        assertThat(endpoint.parameters().get(0).required()).isFalse();
        assertThat(endpoint.securityRequirements()).containsExactly("bearerAuth");
        assertThat(endpoint.errorResponses()).containsKey(401);
        
        assertThat(spec.schemas()).containsKey("User");
        OpenApiSchema user = spec.schemas().get("User");
        assertThat(user.required()).containsExactly("id");
        assertThat(user.nullable()).isFalse();
        
        assertThat(spec.securitySchemes()).containsKey("bearerAuth");
        assertThat(spec.globalSecurityRequirements()).containsExactly("bearerAuth");
    }

    @Test
    void shouldHandleEmptyPathsNode() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths: {}
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).isEmpty();
    }

    @Test
    void shouldHandleMissingPathsNode() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).isEmpty();
    }

    @Test
    void shouldHandleNonObjectPathsNode() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths: "not an object"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).isEmpty();
    }

    @Test
    void shouldHandleEmptyParametersArray() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  parameters: []
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        assertThat(spec.endpoints().get(0).parameters()).isEmpty();
    }

    @Test
    void shouldHandleNonArrayParametersNode() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  parameters: "not an array"
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        assertThat(spec.endpoints().get(0).parameters()).isEmpty();
    }

    @Test
    void shouldHandleParameterWithoutSchema() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  parameters:
                    - name: test
                      in: query
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiParameter param = spec.endpoints().get(0).parameters().get(0);
        assertThat(param.name()).isEqualTo("test");
        assertThat(param.schemaType()).isEqualTo("");
    }

    @Test
    void shouldHandleEmptyResponsesNode() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses: {}
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        assertThat(spec.endpoints().get(0).successResponse()).isNotNull();
    }

    @Test
    void shouldHandleNonObjectResponsesNode() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses: "not an object"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        assertThat(spec.endpoints().get(0).successResponse()).isNotNull();
    }

    @Test
    void shouldHandleNonNumericResponseCode() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    default:
                      description: Default
                    not-a-number:
                      description: Invalid
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        assertThat(spec.endpoints().get(0).errorResponses()).isEmpty();
    }

    @Test
    void shouldHandleResponseWithoutContent() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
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

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiResponse response = spec.endpoints().get(0).successResponse();
        assertThat(response.contentType()).isEqualTo("application/json");
        assertThat(response.schemaType()).isEqualTo("object");
    }

    @Test
    void shouldHandleResponseWithNonObjectContent() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
                      content: "not an object"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiResponse response = spec.endpoints().get(0).successResponse();
        assertThat(response.contentType()).isEqualTo("application/json");
    }

    @Test
    void shouldHandleSchemaWithPropertiesNonObject() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Test:
                  type: object
                  properties: "not an object"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Test");
        assertThat(spec.schemas().get("Test").properties()).isEmpty();
    }

    @Test
    void shouldHandleSchemaWithRequiredNonArray() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Test:
                  type: object
                  required: "not an array"
                  properties:
                    id:
                      type: integer
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Test");
        assertThat(spec.schemas().get("Test").required()).isEmpty();
    }

    @Test
    void shouldHandleSchemaWithEnumNonArray() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Test:
                  type: string
                  enum: "not an array"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Test");
        assertThat(spec.schemas().get("Test").enumValues()).isEmpty();
    }

    @Test
    void shouldHandleSchemaWithAllOfNonArray() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Test:
                  allOf: "not an array"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Test");
        assertThat(spec.schemas().get("Test").allOf()).isEmpty();
    }

    @Test
    void shouldHandleSchemaWithAnyOfNonArray() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Test:
                  anyOf: "not an array"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Test");
        assertThat(spec.schemas().get("Test").anyOf()).isEmpty();
    }

    @Test
    void shouldHandleSchemaWithOneOfNonArray() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Test:
                  oneOf: "not an array"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Test");
        assertThat(spec.schemas().get("Test").oneOf()).isEmpty();
    }

    @Test
    void shouldHandleSchemaWithXmlNonObject() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              schemas:
                Test:
                  type: object
                  xml: "not an object"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.schemas()).containsKey("Test");
        assertThat(spec.schemas().get("Test").xml()).isEmpty();
    }

    @Test
    void shouldHandleSecuritySchemesWithFlowsNonObject() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              securitySchemes:
                test:
                  type: oauth2
                  flows: "not an object"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.securitySchemes()).containsKey("test");
        assertThat(spec.securitySchemes().get("test").flows()).isEmpty();
    }

    @Test
    void shouldHandleSecuritySchemesWithFlowDetailsNonObject() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            components:
              securitySchemes:
                test:
                  type: oauth2
                  flows:
                    authorizationCode:
                      tokenUrl: https://example.com/token
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.securitySchemes()).containsKey("test");
        OpenApiSecurityScheme scheme = spec.securitySchemes().get("test");
        assertThat(scheme.flowDetails()).containsEntry("authorizationCode.tokenUrl", "https://example.com/token");
    }

    @Test
    void shouldHandleSecurityNodeNonArray() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  responses:
                    '200':
                      description: OK
            security: "not an array"
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.globalSecurityRequirements()).isEmpty();
    }

    @Test
    void shouldHandleFindSpecFilesIOException() throws IOException {
        Path restrictedDir = tempDir.resolve("restricted");
        Files.createDirectories(restrictedDir);
        // Note: Can't easily test IOException in findSpecFiles without platform-specific permissions
        // This test ensures the method doesn't throw when called
        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(restrictedDir, restrictedDir);
        assertThat(spec.infoTitle()).isEqualTo("Unknown");
    }

    @Test
    void shouldHandleParameterWithSchemaFormat() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  parameters:
                    - name: dateParam
                      in: query
                      schema:
                        type: string
                        format: date-time
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiParameter param = spec.endpoints().get(0).parameters().get(0);
        assertThat(param.schemaFormat()).isEqualTo("date-time");
    }

    @Test
    void shouldHandleParameterWithRequiredTrue() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /test:
                get:
                  parameters:
                    - name: requiredParam
                      in: query
                      required: true
                      schema:
                        type: string
                  responses:
                    '200':
                      description: OK
            """;

        Path specFile = tempDir.resolve("openapi.yaml");
        Files.writeString(specFile, yamlContent);

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(specFile);

        assertThat(spec.endpoints()).hasSize(1);
        OpenApiParameter param = spec.endpoints().get(0).parameters().get(0);
        assertThat(param.required()).isTrue();
    }

    @Test
    void shouldHandleMultipleServersWithEmptyUrls() throws IOException {
        String yamlContent = """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            servers:
              - url: ""
                description: Empty URL
              - url: https://api.example.com/v1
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

        // Code takes first server's URL even if empty
        assertThat(spec.basePath()).isEqualTo("");
    }
}