package com.backendmcp.analysis;

import com.backendmcp.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.assertj.core.api.Assertions.*;

class OpenApiAnalyzerKill2Test {
    @TempDir Path tempDir;

    @Test
    void extractorsReturnPopulatedValues() throws Exception {
        String yaml = """
openapi: 3.0.1
info:
  title: My API
  version: 2.0.0
servers:
  - url: https://api.example.com
paths:
  /items:
    get:
      operationId: getItems
      parameters:
        - name: q
          in: query
          required: false
          description: search
          schema:
            type: string
            example: foo
      responses:
        '200':
          description: OK
          content:
            application/json:
              schema:
                type: array
        '400':
          description: Bad
components:
  schemas:
    Item:
      type: object
      properties:
        id:
          type: integer
  securitySchemes:
    ApiKey:
      type: apiKey
      in: header
      name: X-API-Key
security:
  - ApiKey: []
""";
        Path f = tempDir.resolve("openapi.yaml");
        Files.writeString(f, yaml);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(f);
        assertThat(spec.infoTitle()).isEqualTo("My API");
        assertThat(spec.infoVersion()).isEqualTo("2.0.0");
        assertThat(spec.basePath()).isEqualTo("https://api.example.com");
        assertThat(spec.endpoints()).hasSize(1);
        OpenApiEndpoint ep = spec.endpoints().get(0);
        assertThat(ep.parameters()).isNotEmpty();
        assertThat(ep.parameters().get(0).name()).isEqualTo("q");
        assertThat(ep.errorResponses()).containsKey(400);
        assertThat(spec.schemas()).containsKey("Item");
        assertThat(spec.securitySchemes()).containsKey("ApiKey");
        assertThat(spec.globalSecurityRequirements()).contains("ApiKey");
    }

    @Test
    void findSpecFilesMatchesOpenApiNames() throws Exception {
        Path root = tempDir.resolve("r");
        Files.createDirectories(root);
        Files.writeString(root.resolve("random.yaml"), "a: b\n");
        Files.writeString(root.resolve("swagger-docs.yaml"), "openapi: 3.0.0\ninfo:\n  title: S\n  version: '1'\npaths: {}\n");
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(root, tempDir.resolve("missing"));
        assertThat(spec.infoTitle()).isEqualTo("S");
    }

    @Test
    void successResponse2xxSelected() throws Exception {
        String yaml = """
openapi: 3.0.0
info: {title: T, version: '1'}
paths:
  /a:
    get:
      responses:
        '201':
          description: Created
          content:
            application/json:
              schema: {type: string}
        '404':
          description: Missing
""";
        Path f = tempDir.resolve("o.yaml"); Files.writeString(f, yaml);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(f);
        assertThat(spec.endpoints().get(0).successResponse().description()).isEqualTo("Created");
    }
}
