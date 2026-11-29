package com.backendmcp.analysis;

import com.backendmcp.model.OpenApiSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class OpenApiAnalyzerKill7Test {

    @Test
    void analyzeReturnsEmptySpecWhenNoFilesFound(@TempDir Path tmp) throws Exception {
        Path backend = tmp.resolve("backend");
        Path specDir = tmp.resolve("specs");
        Files.createDirectories(backend);
        Files.createDirectories(specDir);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(backend, specDir);
        assertThat(spec).isNotNull();
        assertThat(spec.infoTitle()).isEqualTo("Unknown");
        assertThat(spec.infoVersion()).isEqualTo("1.0.0");
        assertThat(spec.endpoints()).isEmpty();
    }

    @Test
    void findSpecFilesIgnoresNonMatchingNames(@TempDir Path tmp) throws Exception {
        Files.writeString(tmp.resolve("readme.yaml"), "openapi: 3.0.0\ninfo:\n  title: T\n  version: 1\npaths: {}\n");
        Files.writeString(tmp.resolve("openapi.yaml"), "openapi: 3.0.0\ninfo:\n  title: Real\n  version: 1\npaths: {}\n");
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(tmp, tmp.resolve("missing"));
        assertThat(spec.infoTitle()).isEqualTo("Real");
    }

    @Test
    void extractEndpointsReturnsEmptyForNonObject(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.json");
        Files.writeString(spec, "{ \"openapi\":\"3.0.0\", \"info\":{\"title\":\"T\",\"version\":\"1\"}, \"paths\": [] }");
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints()).isEmpty();
    }

    @Test
    void extractParametersReturnsEmptyForNonArray(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths:
                  /x:
                    get:
                      operationId: getX
                      parameters: {}
                      responses:
                        '200':
                          description: ok
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints()).hasSize(1);
        assertThat(s.endpoints().get(0).parameters()).isEmpty();
    }

    @Test
    void extractSuccessResponseFallsBackToFirstResponse(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths:
                  /x:
                    get:
                      operationId: getX
                      responses:
                        '404':
                          description: missing
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints()).hasSize(1);
        assertThat(s.endpoints().get(0).successResponse()).isNotNull();
        assertThat(s.endpoints().get(0).successResponse().description()).isEqualTo("missing");
    }

    @Test
    void extractErrorResponsesIgnoresNonObjectAndBadCodes(@TempDir Path tmp) throws Exception {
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
                        '400': {description: bad}
                        'default': {description: def}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.endpoints().get(0).errorResponses()).containsKey(400);
        assertThat(s.endpoints().get(0).errorResponses()).doesNotContainKey(200);
    }

    @Test
    void extractSchemasSecurityGlobalEmptyWhenMissing(@TempDir Path tmp) throws Exception {
        Path spec = tmp.resolve("openapi.yaml");
        Files.writeString(spec, """
                openapi: 3.0.0
                info: {title: T, version: '1'}
                paths: {}
                components:
                  schemas: []
                  securitySchemes: []
                security: {}
                """);
        OpenApiSpec s = new OpenApiAnalyzer().analyze(spec);
        assertThat(s.schemas()).isEmpty();
        assertThat(s.securitySchemes()).isEmpty();
        assertThat(s.globalSecurityRequirements()).isEmpty();
    }
}
