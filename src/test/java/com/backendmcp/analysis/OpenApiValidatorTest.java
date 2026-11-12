package com.backendmcp.analysis;

import com.backendmcp.analysis.OpenApiValidator.ValidationIssue;
import com.backendmcp.analysis.OpenApiValidator.ValidationResult;
import com.backendmcp.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiValidatorTest {

    @TempDir
    Path tempDir;

    private final OpenApiValidator validator = new OpenApiValidator();
    private final OpenApiAnalyzer analyzer = new OpenApiAnalyzer();

    @Test
    void validate_identicalSpecs_returnsNoIssues() throws IOException {
        String spec = createBasicSpec();
        Path contractPath = writeSpec(spec, "contract.yaml");
        Path generatedPath = writeSpec(spec, "generated.yaml");

        ValidationResult result = validator.validate(contractPath, generatedPath);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isFalse();
        assertThat(result.issues()).isEmpty();
    }

    @Test
    void validate_removedEndpoint_reportsError() throws IOException {
        String contractSpec = createSpecWithEndpoint("/users", "GET");
        String generatedSpec = createBasicSpec(); // No endpoints

        Path contractPath = writeSpec(contractSpec, "contract.yaml");
        Path generatedPath = writeSpec(generatedSpec, "generated.yaml");

        ValidationResult result = validator.validate(contractPath, generatedPath);

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.errorCount()).isEqualTo(1);
        assertThat(result.issues().get(0).type()).isEqualTo(ValidationIssue.Type.ENDPOINT_REMOVED);
        assertThat(result.issues().get(0).message()).contains("Endpoint removed");
    }

    @Test
    void validate_newEndpoint_reportsWarning() throws IOException {
        String contractSpec = createBasicSpec();
        String generatedSpec = createSpecWithEndpoint("/users", "GET");

        Path contractPath = writeSpec(contractSpec, "contract.yaml");
        Path generatedPath = writeSpec(generatedSpec, "generated.yaml");

        ValidationResult result = validator.validate(contractPath, generatedPath);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
        assertThat(result.warningCount()).isEqualTo(1);
        assertThat(result.issues().get(0).type()).isEqualTo(ValidationIssue.Type.ENDPOINT_ADDED);
    }

    @Test
    void validate_requiredParameterRemoved_reportsError() throws IOException {
        String contractSpec = createSpecWithRequiredParam();
        String generatedSpec = createSpecWithoutParam();

        Path contractPath = writeSpec(contractSpec, "contract.yaml");
        Path generatedPath = writeSpec(generatedSpec, "generated.yaml");

        ValidationResult result = validator.validate(contractPath, generatedPath);

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.issues().stream()
            .anyMatch(i -> i.type() == ValidationIssue.Type.PARAMETER_REMOVED 
                && i.severity() == ValidationIssue.Severity.ERROR)).isTrue();
    }

    @Test
    void validate_optionalParameterRemoved_reportsWarning() throws IOException {
        String contractSpec = createSpecWithOptionalParam();
        String generatedSpec = createSpecWithoutParam();

        Path contractPath = writeSpec(contractSpec, "contract.yaml");
        Path generatedPath = writeSpec(generatedSpec, "generated.yaml");

        ValidationResult result = validator.validate(contractPath, generatedPath);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
        assertThat(result.issues().stream()
            .anyMatch(i -> i.type() == ValidationIssue.Type.PARAMETER_REMOVED 
                && i.severity() == ValidationIssue.Severity.WARNING)).isTrue();
    }

    @Test
    void validate_parameterTypeChanged_reportsError() throws IOException {
        String contractSpec = createSpecWithStringParam();
        String generatedSpec = createSpecWithIntegerParam();

        Path contractPath = writeSpec(contractSpec, "contract.yaml");
        Path generatedPath = writeSpec(generatedSpec, "generated.yaml");

        ValidationResult result = validator.validate(contractPath, generatedPath);

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.issues().stream()
            .anyMatch(i -> i.type() == ValidationIssue.Type.PARAMETER_CHANGED
                && i.message().contains("type changed"))).isTrue();
    }

    @Test
    void validate_responseContentTypeChanged_reportsError() throws IOException {
        String contractSpec = createSpecWithJsonResponse();
        String generatedSpec = createSpecWithXmlResponse();

        Path contractPath = writeSpec(contractSpec, "contract.yaml");
        Path generatedPath = writeSpec(generatedSpec, "generated.yaml");

        ValidationResult result = validator.validate(contractPath, generatedPath);

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.issues().stream()
            .anyMatch(i -> i.type() == ValidationIssue.Type.RESPONSE_CHANGED
                && i.message().contains("content type"))).isTrue();
    }

    @Test
    void validate_securityRemoved_reportsError() throws IOException {
        String contractSpec = createSpecWithSecurity();
        String generatedSpec = createSpecWithoutSecurity();

        Path contractPath = writeSpec(contractSpec, "contract.yaml");
        Path generatedPath = writeSpec(generatedSpec, "generated.yaml");

        ValidationResult result = validator.validate(contractPath, generatedPath);

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.issues().stream()
            .anyMatch(i -> i.type() == ValidationIssue.Type.SECURITY_CHANGED
                && i.severity() == ValidationIssue.Severity.ERROR)).isTrue();
    }

    @Test
    void validate_majorVersionIncreased_reportsError() throws IOException {
        String contractSpec = createSpecWithVersion("1.0.0");
        String generatedSpec = createSpecWithVersion("2.0.0");

        Path contractPath = writeSpec(contractSpec, "contract.yaml");
        Path generatedPath = writeSpec(generatedSpec, "generated.yaml");

        ValidationResult result = validator.validate(contractPath, generatedPath);

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.issues().stream()
            .anyMatch(i -> i.type() == ValidationIssue.Type.VERSION_CHANGED
                && i.severity() == ValidationIssue.Severity.ERROR)).isTrue();
    }

    @Test
    void validate_endpointDeprecated_reportsWarning() throws IOException {
        String contractSpec = createSpecWithEndpoint("/users", "GET");
        String generatedSpec = createSpecWithDeprecatedEndpoint("/users", "GET");

        Path contractPath = writeSpec(contractSpec, "contract.yaml");
        Path generatedPath = writeSpec(generatedSpec, "generated.yaml");

        ValidationResult result = validator.validate(contractPath, generatedPath);

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.hasWarnings()).isTrue();
        assertThat(result.issues().stream()
            .anyMatch(i -> i.type() == ValidationIssue.Type.ENDPOINT_DEPRECATED)).isTrue();
    }

    private String createBasicSpec() {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths: {}
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """;
    }

    private String createSpecWithEndpoint(String path, String method) {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              %s:
                %s:
                  operationId: testOperation
                  summary: Test endpoint
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """.formatted(path, method.toLowerCase());
    }

    private String createSpecWithDeprecatedEndpoint(String path, String method) {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              %s:
                %s:
                  operationId: testOperation
                  summary: Test endpoint
                  deprecated: true
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """.formatted(path, method.toLowerCase());
    }

    private String createSpecWithRequiredParam() {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users:
                get:
                  operationId: getUsers
                  parameters:
                    - name: id
                      in: query
                      required: true
                      schema:
                        type: string
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """;
    }

    private String createSpecWithOptionalParam() {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users:
                get:
                  operationId: getUsers
                  parameters:
                    - name: filter
                      in: query
                      required: false
                      schema:
                        type: string
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """;
    }

    private String createSpecWithoutParam() {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users:
                get:
                  operationId: getUsers
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """;
    }

    private String createSpecWithStringParam() {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users:
                get:
                  operationId: getUsers
                  parameters:
                    - name: id
                      in: query
                      required: true
                      schema:
                        type: string
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """;
    }

    private String createSpecWithIntegerParam() {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users:
                get:
                  operationId: getUsers
                  parameters:
                    - name: id
                      in: query
                      required: true
                      schema:
                        type: integer
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """;
    }

    private String createSpecWithJsonResponse() {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users:
                get:
                  operationId: getUsers
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """;
    }

    private String createSpecWithXmlResponse() {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users:
                get:
                  operationId: getUsers
                  responses:
                    '200':
                      description: Success
                      content:
                        application/xml:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """;
    }

    private String createSpecWithSecurity() {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users:
                get:
                  operationId: getUsers
                  security:
                    - bearerAuth: []
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes:
                bearerAuth:
                  type: http
                  scheme: bearer
            security:
              - bearerAuth: []
            """;
    }

    private String createSpecWithoutSecurity() {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: 1.0.0
            paths:
              /users:
                get:
                  operationId: getUsers
                  responses:
                    '200':
                      description: Success
                      content:
                        application/json:
                          schema:
                            type: object
            components:
              schemas: {}
              securitySchemes:
                bearerAuth:
                  type: http
                  scheme: bearer
            security: []
            """;
    }

    private String createSpecWithVersion(String version) {
        return """
            openapi: 3.0.0
            info:
              title: Test API
              version: %s
            paths: {}
            components:
              schemas: {}
              securitySchemes: {}
            security: []
            """.formatted(version);
    }

    private Path writeSpec(String spec, String filename) throws IOException {
        Path path = tempDir.resolve(filename);
        Files.writeString(path, spec);
        return path;
    }
}