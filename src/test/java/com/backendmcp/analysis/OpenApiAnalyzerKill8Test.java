package com.backendmcp.analysis;

import com.backendmcp.model.OpenApiSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class OpenApiAnalyzerKill8Test {

    @Test
    void extractEndpointsNonObjectReturnsEmptyNotNull(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.json");
        Files.writeString(spec, "{ \"openapi\":\"3.0.0\", \"info\":{\"title\":\"T\",\"version\":\"1\"}, \"paths\": \"bad\" }");
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints()).isNotNull().isEmpty();
    }

    @Test
    void extractParametersNonArrayReturnsEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths:
                  /x:
                    get:
                      operationId: getX
                      parameters: "bad"
                      responses:
                        '200': {description: ok}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints().get(0).parameters()).isNotNull().isEmpty();
    }

    @Test
    void extractErrorResponsesNonObjectReturnsEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths:
                  /x:
                    get:
                      operationId: getX
                      responses: []
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints().get(0).errorResponses()).isNotNull().isEmpty();
        assertThat(s.endpoints().get(0).successResponse()).isNotNull();
    }

    @Test
    void extractSchemasNonObjectReturnsEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths: {}
                components:
                  schemas: []
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.schemas()).isNotNull().isEmpty();
    }

    @Test
    void extractSecuritySchemesNonObjectReturnsEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths: {}
                components:
                  securitySchemes: []
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.securitySchemes()).isNotNull().isEmpty();
    }

    @Test
    void extractGlobalSecurityNonArrayReturnsEmpty(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths: {}
                security: {}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.globalSecurityRequirements()).isNotNull().isEmpty();
    }

    @Test
    void extractSuccessResponseFallbackWhenNo2xx(@TempDir Path tmp) throws Exception {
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
                        '500': {description: err}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        var sr = s.endpoints().get(0).successResponse();
        assertThat(sr).isNotNull();
        assertThat(sr.description()).isIn("bad","err");
    }

    @Test
    void extractParametersExampleFromSchema(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths:
                  /x:
                    get:
                      operationId: getX
                      parameters:
                        - name: id
                          in: query
                          schema:
                            type: string
                            example: abc
                      responses:
                        '200': {description: ok}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints().get(0).parameters().get(0).example()).isEqualTo("abc");
    }

    @Test
    void findSpecFilesMatchesOpenApiSwaggerApiDocs(@TempDir Path tmp) throws Exception {
        Files.writeString(tmp.resolve("swagger.json"), "{ \"openapi\":\"3.0.0\", \"info\":{\"title\":\"S\",\"version\":\"1\"}, \"paths\": {} }");
        Files.writeString(tmp.resolve("random.json"), "{ \"openapi\":\"3.0.0\", \"info\":{\"title\":\"R\",\"version\":\"1\"}, \"paths\": {} }");
        OpenApiSpec s = new OpenApiAnalyzer().analyze(tmp, tmp.resolve("nope"));
        assertThat(s.infoTitle()).isEqualTo("S");
    }
}
