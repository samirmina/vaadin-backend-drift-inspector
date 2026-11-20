package com.backendmcp.analysis.cors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CorsAnalyzerTest {

    @Test
    void emptyProjectReportsNoCors(@TempDir Path root) {
        CorsAnalyzer analyzer = new CorsAnalyzer();
        CorsAnalyzer.CorsAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertFalse(r.hasCorsConfig());
        assertEquals(0, r.crossOriginClassCount());
        assertEquals(0, r.corsConfigClassCount());
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.toSummary().contains("CORS"));
    }

    @Test
    void detectsCrossOriginWithoutGlobalConfig(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Api.java"),
                "import org.springframework.web.bind.annotation.CrossOrigin;\n" +
                "import org.springframework.web.bind.annotation.RestController;\n" +
                "@RestController\n" +
                "@CrossOrigin(origins=\"*\")\n" +
                "public class Api {}\n");
        CorsAnalyzer analyzer = new CorsAnalyzer();
        CorsAnalyzer.CorsAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasCorsConfig());
        assertTrue(r.crossOriginClassCount() >= 1);
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.toSummary().contains("CrossOrigin") || r.toSummary().contains("Classes with"));
    }

    @Test
    void detectsSpringCorsConfigAndCorsConfigClass(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "spring.mvc.cors.mappings=/api/**\n");
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("CorsCfg.java"),
                "import org.springframework.web.cors.CorsConfigurationSource;\n" +
                "public class CorsCfg implements CorsConfigurationSource {}\n");
        CorsAnalyzer analyzer = new CorsAnalyzer();
        CorsAnalyzer.CorsAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasCorsConfig());
        assertTrue(r.hasSpringCorsConfig());
        assertTrue(r.corsConfigClassCount() >= 1);
        assertNotNull(r.findings());
        assertTrue(r.toSummary().contains("Has Spring CORS config"));
    }

    @Test
    void findingAndResultAccessors() {
        CorsAnalyzer.CorsFinding f = new CorsAnalyzer.CorsFinding("R", "Critical", "fp", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Critical", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        CorsAnalyzer.CorsAnalysisResult r = new CorsAnalyzer.CorsAnalysisResult(
                java.util.List.of(f), 1, 1, 1, true, true, true);
        assertEquals(1, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(0, r.mediumCount());
        assertEquals(0, r.lowCount());
        assertEquals(1, r.crossOriginClassCount());
        assertEquals(1, r.corsConfigClassCount());
        assertEquals(1, r.permissiveCorsFileCount());
        assertTrue(r.hasCorsConfig());
        assertTrue(r.hasSpringCorsConfig());
        assertTrue(r.hasPermissiveOrigins());
        assertTrue(r.hasCritical());
        assertFalse(r.hasHigh());
        assertTrue(r.toSummary().contains("R"));
    }
}
