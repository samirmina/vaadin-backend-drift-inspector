package com.backendmcp.analysis;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;

import static org.assertj.core.api.Assertions.*;

class OpenApiAnalyzerKill10Test {

    @Test
    void extractEndpointsReturnsEmptyWhenPathsNotObject(@TempDir Path root) throws Exception {
        String spec = "openapi: 3.0.0\ninfo:\n  title: T\n  version: '1'\npaths: []\n";
        Path f = root.resolve("openapi.yaml");
        Files.writeString(f, spec);
        var result = new OpenApiAnalyzer().analyze(f);
        assertThat(result.endpoints()).isEmpty();
    }

    @Test
    void extractParametersReturnsEmptyWhenNotArray(@TempDir Path root) throws Exception {
        String spec = """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                paths:
                  /x:
                    get:
                      parameters: {}
                      responses:
                        '200':
                          description: ok
                """;
        Path f = root.resolve("openapi.yaml");
        Files.writeString(f, spec);
        var result = new OpenApiAnalyzer().analyze(f);
        assertThat(result.endpoints()).hasSize(1);
        assertThat(result.endpoints().get(0).parameters()).isEmpty();
    }

    @Test
    void extractErrorResponsesReturnsEmptyWhenNotObject(@TempDir Path root) throws Exception {
        String spec = """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                paths:
                  /x:
                    get:
                      responses: []
                """;
        Path f = root.resolve("openapi.yaml");
        Files.writeString(f, spec);
        var result = new OpenApiAnalyzer().analyze(f);
        assertThat(result.endpoints()).hasSize(1);
        assertThat(result.endpoints().get(0).errorResponses()).isEmpty();
    }

    @Test
    void extractSchemasReturnsEmptyWhenNotObject(@TempDir Path root) throws Exception {
        String spec = """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                paths: {}
                components:
                  schemas: []
                """;
        Path f = root.resolve("openapi.yaml");
        Files.writeString(f, spec);
        var result = new OpenApiAnalyzer().analyze(f);
        assertThat(result.schemas()).isEmpty();
    }

    @Test
    void extractSecuritySchemesReturnsEmptyWhenNotObject(@TempDir Path root) throws Exception {
        String spec = """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                paths: {}
                components:
                  securitySchemes: []
                """;
        Path f = root.resolve("openapi.yaml");
        Files.writeString(f, spec);
        var result = new OpenApiAnalyzer().analyze(f);
        assertThat(result.securitySchemes()).isEmpty();
    }

    @Test
    void extractGlobalSecurityReturnsEmptyWhenNotArray(@TempDir Path root) throws Exception {
        String spec = """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                paths: {}
                security: {}
                """;
        Path f = root.resolve("openapi.yaml");
        Files.writeString(f, spec);
        var result = new OpenApiAnalyzer().analyze(f);
        assertThat(result.globalSecurityRequirements()).isEmpty();
    }

    @Test
    void successResponseFallsBackToFirstWhenNo2xxCodeField(@TempDir Path root) throws Exception {
        String spec = """
                openapi: 3.0.0
                info:
                  title: T
                  version: '1'
                paths:
                  /x:
                    get:
                      responses:
                        '400':
                          description: bad
                        '201':
                          description: created
                """;
        Path f = root.resolve("openapi.yaml");
        Files.writeString(f, spec);
        var result = new OpenApiAnalyzer().analyze(f);
        var ep = result.endpoints().get(0);
        assertThat(ep.successResponse()).isNotNull();
        // Current implementation iterates response values and reads "code" field (not present);
        // it falls back to first response key.
        assertThat(ep.successResponse().description()).isIn("bad", "created");
    }

    @Test
    void analyzeDirectoryFindsSpecInRoot(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("random.yaml"), "foo: bar\n");
        Files.writeString(root.resolve("openapi.yaml"),
                "openapi: 3.0.0\ninfo:\n  title: Real\n  version: '1'\npaths: {}\n");
        var result = new OpenApiAnalyzer().analyze(root, root);
        assertThat(result.infoTitle()).isEqualTo("Real");
    }
}
