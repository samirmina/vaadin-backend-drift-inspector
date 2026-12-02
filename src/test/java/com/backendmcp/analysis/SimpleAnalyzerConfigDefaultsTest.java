package com.backendmcp.analysis;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.analysis.actuator.ActuatorExposureAnalyzer;
import com.backendmcp.analysis.cors.CorsAnalyzer;
import com.backendmcp.analysis.quality.CodeQualityAnalyzer;
import com.backendmcp.analysis.swagger.SwaggerExposureAnalyzer;
import com.backendmcp.analysis.testing.TestQualityAnalyzer;
import com.backendmcp.analysis.validation.ValidationAnalyzer;
import com.backendmcp.analysis.versioning.ApiVersioningAnalyzer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

class SimpleAnalyzerConfigDefaultsTest {
    @TempDir Path tempDir;

    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER = new com.fasterxml.jackson.databind.ObjectMapper()
            .disable(com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS)
            .setVisibility(com.fasterxml.jackson.annotation.PropertyAccessor.FIELD, com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.ANY);
    private <T> void assertDefaultPreserved(BiFunction<Path, DriftInspectorConfig, T> withConfig, T baseline, T withDefault) {
        assertNotNull(baseline);
        assertNotNull(withDefault);
        try {
            assertEquals(MAPPER.writeValueAsString(baseline), MAPPER.writeValueAsString(withDefault));
        } catch (Exception e) { fail(e); }
    }

    @Test void actuatorExposure() { var a=new ActuatorExposureAnalyzer(); assertDefaultPreserved(a::analyze, a.analyze(tempDir), a.analyze(tempDir,new DriftInspectorConfig())); }
    @Test void apiVersioning() { var a=new ApiVersioningAnalyzer(); assertDefaultPreserved(a::analyze, a.analyze(tempDir), a.analyze(tempDir,new DriftInspectorConfig())); }
    @Test void cors() { var a=new CorsAnalyzer(); assertDefaultPreserved(a::analyze, a.analyze(tempDir), a.analyze(tempDir,new DriftInspectorConfig())); }
    @Test void codeQuality() { var a=new CodeQualityAnalyzer(); assertDefaultPreserved(a::analyze, a.analyze(tempDir), a.analyze(tempDir,new DriftInspectorConfig())); }
    @Test void swaggerExposure() { var a=new SwaggerExposureAnalyzer(); assertDefaultPreserved(a::analyze, a.analyze(tempDir), a.analyze(tempDir,new DriftInspectorConfig())); }
    @Test void testQuality() { var a=new TestQualityAnalyzer(); assertDefaultPreserved(a::analyze, a.analyze(tempDir), a.analyze(tempDir,new DriftInspectorConfig())); }
    @Test void validation() { var a=new ValidationAnalyzer(); assertDefaultPreserved(a::analyze, a.analyze(tempDir), a.analyze(tempDir,new DriftInspectorConfig())); }
    @Test void performance() { var a=new com.backendmcp.performance.PerformanceAnalyzer(tempDir); assertDefaultPreserved(a::analyze, a.analyze(tempDir), a.analyze(tempDir,new DriftInspectorConfig())); }
    @Test void pipeline() { var a=new com.backendmcp.pipeline.PipelineAnalyzer(tempDir); assertDefaultPreserved(a::analyze, a.analyze(tempDir), a.analyze(tempDir,new DriftInspectorConfig())); }
    @Test void securityDeepScan() { var a=new com.backendmcp.security.SecurityDeepScanAnalyzer(); assertDefaultPreserved(a::analyze, a.analyze(tempDir), a.analyze(tempDir,new DriftInspectorConfig())); }
}
