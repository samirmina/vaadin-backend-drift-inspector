package com.backendmcp.analysis;

import com.backendmcp.analysis.OpenApiValidator.ValidationIssue;
import com.backendmcp.analysis.OpenApiValidator.ValidationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiValidatorMutation3Test {

    @Test
    void versionMajorDecreaseAndEqualNoError(@TempDir Path tempDir) throws Exception {
        OpenApiValidator v = new OpenApiValidator();
        Path c2 = tempDir.resolve("c2.yaml"); Path g1 = tempDir.resolve("g1.yaml");
        Files.writeString(c2, specVersion("2.0.0"));
        Files.writeString(g1, specVersion("1.0.0"));
        ValidationResult r = v.validate(c2, g1);
        assertTrue(r.hasErrors());
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.VERSION_CHANGED && i.message().contains("decreased")));

        Path c1 = tempDir.resolve("c1.yaml"); Path g1b = tempDir.resolve("g1b.yaml");
        Files.writeString(c1, specVersion("1.0.0"));
        Files.writeString(g1b, specVersion("1.1.0"));
        ValidationResult sameMajor = v.validate(c1, g1b);
        assertFalse(sameMajor.hasErrors());
        assertTrue(sameMajor.issues().isEmpty());
    }

    @Test
    void unparseableVersionWarns(@TempDir Path tempDir) throws Exception {
        Path c = tempDir.resolve("c.yaml"); Path g = tempDir.resolve("g.yaml");
        Files.writeString(c, specVersion("1.0.0"));
        Files.writeString(g, specVersion("vNext"));
        ValidationResult r = new OpenApiValidator().validate(c, g);
        assertTrue(r.hasWarnings());
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.VERSION_CHANGED && i.severity() == ValidationIssue.Severity.WARNING));
    }

    @Test
    void endpointSecurityAddedWarnsAndGlobalRemovedErrors(@TempDir Path tempDir) throws Exception {
        String contract = """
            openapi: 3.0.0
            info: {title: T, version: 1.0.0}
            paths:
              /p:
                get:
                  operationId: op
                  responses:
                    '200': {description: ok, content: {application/json: {schema: {type: object}}}}
            components:
              schemas: {}
              securitySchemes:
                bearerAuth: {type: http, scheme: bearer}
            security:
              - bearerAuth: []
            """;
        String generated = """
            openapi: 3.0.0
            info: {title: T, version: 1.0.0}
            paths:
              /p:
                get:
                  operationId: op
                  security:
                    - bearerAuth: []
                  responses:
                    '200': {description: ok, content: {application/json: {schema: {type: object}}}}
            components:
              schemas: {}
              securitySchemes:
                bearerAuth: {type: http, scheme: bearer}
            security: []
            """;
        Path c = tempDir.resolve("c.yaml"); Files.writeString(c, contract);
        Path g = tempDir.resolve("g.yaml"); Files.writeString(g, generated);
        ValidationResult r = new OpenApiValidator().validate(c, g);
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.SECURITY_CHANGED && i.severity() == ValidationIssue.Severity.WARNING && i.message().contains("added to endpoint")));
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.SECURITY_CHANGED && i.severity() == ValidationIssue.Severity.ERROR && i.message().contains("Global security requirement removed")));
    }

    private static String specVersion(String v) {
        return """
            openapi: 3.0.0
            info:
              title: T
              version: %s
            paths: {}
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """.formatted(v);
    }
}
