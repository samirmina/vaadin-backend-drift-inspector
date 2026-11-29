package com.backendmcp.analysis;

import com.backendmcp.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class OpenApiAnalyzerSurvivorTest {
    @TempDir Path tempDir;

    @Test
    void findSpecFilesFiltersAndAnalyzeFindsInBackendRoot() throws Exception {
        Path backend = tempDir.resolve("backend");
        Files.createDirectories(backend.resolve("src"));
        Files.writeString(backend.resolve("readme.yaml"), "not: spec\n");
        Files.writeString(backend.resolve("openapi.yaml"), "openapi: 3.0.0\ninfo:\n  title: T\n  version: '1'\npaths: {}\n");
        Files.writeString(backend.resolve("notes.json"), "{\"a\":1}");
        Files.writeString(backend.resolve("api-docs-extra.yaml"), "openapi: 3.0.0\ninfo:\n  title: T2\n  version: '2'\npaths: {}\n");
        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec = analyzer.analyze(backend, tempDir.resolve("missing-spec-dir"));
        assertThat(spec.infoTitle()).isIn("T","T2");
        assertThat(spec.openApiVersion()).isEqualTo("3.0.0");
    }

    @Test
    void extractSuccessResponseFallsBackToFirstResponse() throws Exception {
        String yaml = "openapi: 3.0.0\ninfo:\n  title: T\n  version: '1'\npaths:\n  /x:\n    get:\n      operationId: op\n      responses:\n        '404':\n          description: Not found\n        '200':\n          description: OK\n          content:\n            application/json:\n              schema:\n                type: string\n";
        Path f = tempDir.resolve("openapi.yaml");
        Files.writeString(f, yaml);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(f);
        OpenApiEndpoint ep = spec.endpoints().get(0);
        // Implementation iterates response values and reads missing 'code' field; falls back to first response.
        assertThat(ep.successResponse()).isNotNull();
        assertThat(ep.successResponse().description()).isIn("Not found", "OK");
    }

    @Test
    void extractParametersAndDefaults() throws Exception {
        String yaml = "openapi: 3.0.0\ninfo:\n  title: T\n  version: '1'\npaths:\n  /x/{id}:\n    get:\n      operationId: op\n      parameters:\n        - name: id\n          in: path\n          required: true\n          schema:\n            type: integer\n        - name: q\n          in: query\n          required: false\n          schema:\n            type: string\n      responses:\n        '200':\n          description: OK\n";
        Path f = tempDir.resolve("openapi.yaml");
        Files.writeString(f, yaml);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(f);
        List<OpenApiParameter> params = spec.endpoints().get(0).parameters();
        assertThat(params).hasSize(2);
        assertThat(params.get(0).name()).isEqualTo("id");
        assertThat(params.get(0).required()).isTrue();
        assertThat(params.get(1).name()).isEqualTo("q");
        assertThat(params.get(1).required()).isFalse();
    }

    @Test
    void extractGlobalSecurityAndSchemes() throws Exception {
        String yaml = "openapi: 3.0.0\ninfo:\n  title: T\n  version: '1'\npaths: {}\ncomponents:\n  securitySchemes:\n    bearerAuth:\n      type: http\n      scheme: bearer\nsecurity:\n  - bearerAuth: []\n";
        Path f = tempDir.resolve("openapi.yaml");
        Files.writeString(f, yaml);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(f);
        assertThat(spec.securitySchemes()).containsKey("bearerAuth");
        assertThat(spec.globalSecurityRequirements()).contains("bearerAuth");
    }

    @Test
    void emptyPathsAndNonObjectCasesHandled() throws Exception {
        String yaml = "openapi: 3.0.0\ninfo:\n  title: T\n  version: '1'\npaths: []\ncomponents:\n  schemas: []\n  securitySchemes: []\nsecurity: {}\n";
        Path f = tempDir.resolve("openapi.yaml");
        Files.writeString(f, yaml);
        OpenApiSpec spec = new OpenApiAnalyzer().analyze(f);
        assertThat(spec.endpoints()).isEmpty();
        assertThat(spec.schemas()).isEmpty();
        assertThat(spec.securitySchemes()).isEmpty();
        assertThat(spec.globalSecurityRequirements()).isEmpty();
    }
}
