package com.backendmcp.analysis;

import com.backendmcp.analysis.OpenApiValidator.ValidationIssue;
import com.backendmcp.analysis.OpenApiValidator.ValidationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiValidatorMutationTest {

    @Test
    void validationResultSummaryAndCounts() {
        ValidationIssue e = new ValidationIssue(ValidationIssue.Severity.ERROR, ValidationIssue.Type.ENDPOINT_REMOVED, "gone", "/a", "GET");
        ValidationIssue w = new ValidationIssue(ValidationIssue.Severity.WARNING, ValidationIssue.Type.ENDPOINT_ADDED, "new", "", "POST");
        ValidationResult r = new ValidationResult(List.of(e, w), true, true);
        assertTrue(r.hasErrors());
        assertTrue(r.hasWarnings());
        assertEquals(1, r.errorCount());
        assertEquals(1, r.warningCount());
        String s = r.toSummary();
        assertTrue(s.contains("Errors: 1"));
        assertTrue(s.contains("Warnings: 1"));
        assertTrue(s.contains("[ERROR] ENDPOINT_REMOVED: gone (/a)"));
        assertTrue(s.contains("[WARNING] ENDPOINT_ADDED: new"));
        assertFalse(s.contains("new ("));
        assertEquals("GET", e.method());
        assertEquals("/a", e.path());
        assertEquals("gone", e.message());
    }

    @Test
    void validateDetectsSchemaSecurityAndResponseChanges(@TempDir Path tempDir) throws Exception {
        String contract = """
            openapi: 3.0.0
            info: {title: T, version: 1.0.0}
            paths:
              /users:
                get:
                  operationId: getUsers
                  security:
                    - bearerAuth: []
                  parameters:
                    - name: id
                      in: query
                      required: false
                      schema: {type: string}
                  responses:
                    '200':
                      description: ok
                      content:
                        application/json:
                          schema:
                            $ref: '#/components/schemas/User'
                    '400':
                      description: bad
                      content:
                        application/json:
                          schema:
                            $ref: '#/components/schemas/Error'
            components:
              schemas:
                User: {type: object}
                Error: {type: object}
              securitySchemes:
                bearerAuth: {type: http, scheme: bearer}
            security:
              - bearerAuth: []
            """;
        String generated = """
            openapi: 3.0.0
            info: {title: T, version: 1.0.0}
            paths:
              /users:
                get:
                  operationId: getUsers
                  parameters:
                    - name: id
                      in: query
                      required: true
                      schema: {type: integer}
                  responses:
                    '200':
                      description: ok
                      content:
                        application/json:
                          schema:
                            $ref: '#/components/schemas/UserV2'
            components:
              schemas:
                UserV2: {type: object}
              securitySchemes: {}
            security: []
            """;
        Path c = tempDir.resolve("c.yaml"); Files.writeString(c, contract);
        Path g = tempDir.resolve("g.yaml"); Files.writeString(g, generated);
        ValidationResult r = new OpenApiValidator().validate(c, g);
        assertTrue(r.hasErrors());
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.PARAMETER_CHANGED && i.message().contains("optional to required")));
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.PARAMETER_CHANGED && i.message().contains("type changed")));
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.RESPONSE_CHANGED && i.message().contains("schema changed")));
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.RESPONSE_CHANGED && i.message().contains("Error response removed")));
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.SECURITY_CHANGED && i.message().contains("removed from endpoint")));
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.SECURITY_CHANGED && i.message().contains("Global security requirement removed")));
        assertTrue(r.issues().stream().anyMatch(i -> i.type() == ValidationIssue.Type.SCHEMA_REMOVED));
    }
}
