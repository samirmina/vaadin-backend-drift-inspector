package com.backendmcp.model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ModelPackageCoverageTest {

    @Test
    void openApiDriftReport_fromDrifts_coversAllSeverityBranches() {
        OpenApiDrift critical = new OpenApiDrift(
            OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI,
            OpenApiDrift.Severity.CRITICAL,
            "loc", "desc", "rec", "ce", "oa", "vp", Map.of()
        );
        OpenApiDrift high = new OpenApiDrift(
            OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER,
            OpenApiDrift.Severity.HIGH,
            "loc", "desc", "rec", "ce", "oa", "vp", Map.of()
        );
        OpenApiDrift medium = new OpenApiDrift(
            OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI,
            OpenApiDrift.Severity.MEDIUM,
            "loc", "desc", "rec", "ce", "oa", "vp", Map.of()
        );
        OpenApiDrift low = new OpenApiDrift(
            OpenApiDrift.DriftType.OPENAPI_NOT_IN_VAADIN,
            OpenApiDrift.Severity.LOW,
            "loc", "desc", "rec", "ce", "oa", "vp", Map.of()
        );
        OpenApiDrift info = new OpenApiDrift(
            OpenApiDrift.DriftType.PATH_MISMATCH,
            OpenApiDrift.Severity.INFO,
            "loc", "desc", "rec", "ce", "oa", "vp", Map.of()
        );

        OpenApiDriftReport report = OpenApiDriftReport.fromDrifts(List.of(critical, high, medium, low, info));

        assertThat(report.totalDrifts()).isEqualTo(5);
        assertThat(report.criticalCount()).isEqualTo(1);
        assertThat(report.highCount()).isEqualTo(1);
        assertThat(report.mediumCount()).isEqualTo(1);
        assertThat(report.lowCount()).isEqualTo(1);
        assertThat(report.infoCount()).isEqualTo(1);
        assertThat(report.driftsByType()).hasSize(5);
    }

    @Test
    void openApiDriftReport_fromDrifts_withMultipleSameType_aggregatesCorrectly() {
        OpenApiDrift drift1 = new OpenApiDrift(
            OpenApiDrift.DriftType.PATH_MISMATCH, OpenApiDrift.Severity.HIGH, "loc1", "d1", "r1", "ce1", "oa1", "vp1", Map.of()
        );
        OpenApiDrift drift2 = new OpenApiDrift(
            OpenApiDrift.DriftType.PATH_MISMATCH, OpenApiDrift.Severity.MEDIUM, "loc2", "d2", "r2", "ce2", "oa2", "vp2", Map.of()
        );
        OpenApiDrift drift3 = new OpenApiDrift(
            OpenApiDrift.DriftType.METHOD_MISMATCH, OpenApiDrift.Severity.CRITICAL, "loc3", "d3", "r3", "ce3", "oa3", "vp3", Map.of()
        );

        OpenApiDriftReport report = OpenApiDriftReport.fromDrifts(List.of(drift1, drift2, drift3));

        assertThat(report.totalDrifts()).isEqualTo(3);
        assertThat(report.criticalCount()).isEqualTo(1);
        assertThat(report.highCount()).isEqualTo(1);
        assertThat(report.mediumCount()).isEqualTo(1);
        assertThat(report.lowCount()).isZero();
        assertThat(report.infoCount()).isZero();
        assertThat(report.driftsByType().get("PATH_MISMATCH")).isEqualTo(2);
        assertThat(report.driftsByType().get("METHOD_MISMATCH")).isEqualTo(1);
    }

    @Test
    void openApiDriftReport_fromDrifts_withEmptyList_returnsZeroCounts() {
        OpenApiDriftReport report = OpenApiDriftReport.fromDrifts(List.of());

        assertThat(report.totalDrifts()).isZero();
        assertThat(report.criticalCount()).isZero();
        assertThat(report.highCount()).isZero();
        assertThat(report.mediumCount()).isZero();
        assertThat(report.lowCount()).isZero();
        assertThat(report.infoCount()).isZero();
        assertThat(report.driftsByType()).isEmpty();
    }

    @Test
    void openApiDriftReport_constructor_andGetters() {
        OpenApiDrift drift = new OpenApiDrift(
            OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI,
            OpenApiDrift.Severity.CRITICAL,
            "location", "description", "recommendation",
            "controllerEndpoint", "openApiPath", "vaadinPath",
            Map.of("key", "value")
        );

        OpenApiDriftReport report = new OpenApiDriftReport(
            List.of(drift), 1, 1, 0, 0, 0, 0, Map.of("TYPE", 1)
        );

        assertThat(report.drifts()).hasSize(1);
        assertThat(report.totalDrifts()).isEqualTo(1);
        assertThat(report.criticalCount()).isEqualTo(1);
        assertThat(report.highCount()).isZero();
        assertThat(report.mediumCount()).isZero();
        assertThat(report.lowCount()).isZero();
        assertThat(report.infoCount()).isZero();
        assertThat(report.driftsByType()).containsEntry("TYPE", 1);
    }

    @Test
    void openApiSchema_fullConstructor_allFields() {
        OpenApiSchema nested = new OpenApiSchema("string");
        OpenApiSchema schema = new OpenApiSchema(
            "object", "format-value", "#/ref", "description", "title",
            List.of("required1", "required2"),
            Map.of("prop1", nested, "prop2", new OpenApiSchema("integer")),
            nested,
            Map.of("enum1", "value1", "enum2", "value2"),
            "example-value", "default-value", "discriminator-value",
            Map.of("allOf1", nested),
            Map.of("anyOf1", nested),
            Map.of("oneOf1", nested),
            Map.of("xml-key", "xml-value"),
            true, true, true, true
        );

        assertThat(schema.type()).isEqualTo("object");
        assertThat(schema.format()).isEqualTo("format-value");
        assertThat(schema.ref()).isEqualTo("#/ref");
        assertThat(schema.description()).isEqualTo("description");
        assertThat(schema.title()).isEqualTo("title");
        assertThat(schema.required()).containsExactly("required1", "required2");
        assertThat(schema.properties()).hasSize(2);
        assertThat(schema.items()).isEqualTo(nested);
        assertThat(schema.enumValues()).containsEntry("enum1", "value1");
        assertThat(schema.example()).isEqualTo("example-value");
        assertThat(schema.defaultValue()).isEqualTo("default-value");
        assertThat(schema.discriminator()).isEqualTo("discriminator-value");
        assertThat(schema.allOf()).hasSize(1);
        assertThat(schema.anyOf()).hasSize(1);
        assertThat(schema.oneOf()).hasSize(1);
        assertThat(schema.xml()).containsEntry("xml-key", "xml-value");
        assertThat(schema.nullable()).isTrue();
        assertThat(schema.deprecated()).isTrue();
        assertThat(schema.readOnly()).isTrue();
        assertThat(schema.writeOnly()).isTrue();
    }

    @Test
    void openApiSchema_typeOnlyConstructor_setsDefaults() {
        OpenApiSchema schema = new OpenApiSchema("string");

        assertThat(schema.type()).isEqualTo("string");
        assertThat(schema.format()).isNull();
        assertThat(schema.ref()).isNull();
        assertThat(schema.description()).isNull();
        assertThat(schema.title()).isNull();
        assertThat(schema.required()).isEmpty();
        assertThat(schema.properties()).isEmpty();
        assertThat(schema.items()).isNull();
        assertThat(schema.enumValues()).isEmpty();
        assertThat(schema.example()).isNull();
        assertThat(schema.defaultValue()).isNull();
        assertThat(schema.discriminator()).isNull();
        assertThat(schema.allOf()).isEmpty();
        assertThat(schema.anyOf()).isEmpty();
        assertThat(schema.oneOf()).isEmpty();
        assertThat(schema.xml()).isEmpty();
        assertThat(schema.nullable()).isFalse();
        assertThat(schema.deprecated()).isFalse();
        assertThat(schema.readOnly()).isFalse();
        assertThat(schema.writeOnly()).isFalse();
    }

    @Test
    void openApiSchema_refConstructor_setsRefOnly() {
        OpenApiSchema schema = new OpenApiSchema("#/components/schemas/MySchema", true);

        assertThat(schema.type()).isNull();
        assertThat(schema.ref()).isEqualTo("#/components/schemas/MySchema");
        assertThat(schema.format()).isNull();
        assertThat(schema.description()).isNull();
    }

    @Test
    void openApiDrift_fullConstructor_allFields() {
        OpenApiDrift drift = new OpenApiDrift(
            OpenApiDrift.DriftType.PATH_MISMATCH,
            OpenApiDrift.Severity.HIGH,
            "com.example.Controller.method",
            "Path mismatch detected",
            "Update OpenAPI spec to match controller",
            "GET /api/users/{id}",
            "GET /api/users/{userId}",
            "/users/{id}",
            Map.of("controllerPathVar", "id", "openApiPathVar", "userId")
        );

        assertThat(drift.type()).isEqualTo(OpenApiDrift.DriftType.PATH_MISMATCH);
        assertThat(drift.severity()).isEqualTo(OpenApiDrift.Severity.HIGH);
        assertThat(drift.location()).isEqualTo("com.example.Controller.method");
        assertThat(drift.description()).isEqualTo("Path mismatch detected");
        assertThat(drift.recommendation()).isEqualTo("Update OpenAPI spec to match controller");
        assertThat(drift.controllerEndpoint()).isEqualTo("GET /api/users/{id}");
        assertThat(drift.openApiPath()).isEqualTo("GET /api/users/{userId}");
        assertThat(drift.vaadinPath()).isEqualTo("/users/{id}");
        assertThat(drift.details()).containsEntry("controllerPathVar", "id");
        assertThat(drift.details()).containsEntry("openApiPathVar", "userId");
    }

    @Test
    void openApiDrift_toString_includesAllFields() {
        OpenApiDrift drift = new OpenApiDrift(
            OpenApiDrift.DriftType.METHOD_MISMATCH,
            OpenApiDrift.Severity.MEDIUM,
            "location", "desc", "rec", "ce", "oa", "vp", Map.of()
        );

        String toString = drift.toString();

        assertThat(toString).contains("METHOD_MISMATCH");
        assertThat(toString).contains("MEDIUM");
        assertThat(toString).contains("location");
        assertThat(toString).contains("desc");
        assertThat(toString).contains("ce");
        assertThat(toString).contains("oa");
        assertThat(toString).contains("vp");
    }

    @Test
    void openApiDriftDriftType_allValuesHaveDefaultDescription() {
        for (OpenApiDrift.DriftType type : OpenApiDrift.DriftType.values()) {
            assertThat(type.getDefaultDescription()).isNotNull().isNotEmpty();
        }
    }

    @Test
    void openApiDriftSeverity_allValuesHaveValue() {
        for (OpenApiDrift.Severity severity : OpenApiDrift.Severity.values()) {
            assertThat(severity.getValue()).isNotNull().isNotEmpty();
        }
    }

    @Test
    void openApiSecurityScheme_fullConstructor_allFields() {
        OpenApiSecurityScheme scheme = new OpenApiSecurityScheme(
            "oauth2", "OAuth2 description", "oauth2", "header", "bearer", "JWT",
            "https://example.com/.well-known/openid-configuration",
            List.of("authorizationCode", "clientCredentials"),
            Map.of("authorizationCode", "https://auth.example.com/oauth/token")
        );

        assertThat(scheme.type()).isEqualTo("oauth2");
        assertThat(scheme.description()).isEqualTo("OAuth2 description");
        assertThat(scheme.name()).isEqualTo("oauth2");
        assertThat(scheme.in()).isEqualTo("header");
        assertThat(scheme.scheme()).isEqualTo("bearer");
        assertThat(scheme.bearerFormat()).isEqualTo("JWT");
        assertThat(scheme.openIdConnectUrl()).isEqualTo("https://example.com/.well-known/openid-configuration");
        assertThat(scheme.flows()).containsExactly("authorizationCode", "clientCredentials");
        assertThat(scheme.flowDetails()).containsEntry("authorizationCode", "https://auth.example.com/oauth/token");
    }

    @Test
    void openApiSecurityScheme_typeAndSchemeConstructor_setsDefaults() {
        OpenApiSecurityScheme scheme = new OpenApiSecurityScheme("apiKey", "header");

        assertThat(scheme.type()).isEqualTo("apiKey");
        assertThat(scheme.scheme()).isEqualTo("header");
        assertThat(scheme.description()).isNull();
        assertThat(scheme.name()).isNull();
        assertThat(scheme.in()).isNull();
        assertThat(scheme.bearerFormat()).isNull();
        assertThat(scheme.openIdConnectUrl()).isNull();
        assertThat(scheme.flows()).isEmpty();
        assertThat(scheme.flowDetails()).isEmpty();
    }
}