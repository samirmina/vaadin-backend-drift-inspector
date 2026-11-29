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
    void detectsPermissiveOriginsAndMissingGlobalConfig(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Api.java"),
                "import org.springframework.web.bind.annotation.*;\n" +
                "@RestController\n" +
                "@CrossOrigin(allowedOrigins=\"*\", allowedHeaders=\"*\")\n" +
                "public class Api { @GetMapping(\"/a\") public String a(){return \"a\";} }\n");
        CorsAnalyzer analyzer = new CorsAnalyzer();
        CorsAnalyzer.CorsAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasCorsConfig());
        assertTrue(r.hasPermissiveOrigins());
        assertEquals(1, r.crossOriginClassCount());
        assertEquals(1, r.permissiveCorsFileCount());
        assertTrue(r.highCount() >= 1);
        assertTrue(r.findings().stream().anyMatch(f -> "PERMISSIVE_CORS_ORIGINS".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_CORS_CONFIG".equals(f.ruleId())));
    }

    @Test
    void crossOriginWithSpecificOriginsNoMissingConfigWhenGlobalPresent(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/resources"));
        Files.writeString(root.resolve("src/main/resources/application.properties"), "spring.mvc.cors.mappings[0].path-pattern=/api/**\n");
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Api.java"),
                "import org.springframework.web.bind.annotation.*;\n" +
                "@RestController\n" +
                "@CrossOrigin(origins=\"https://example.com\")\n" +
                "public class Api {}\n");
        CorsAnalyzer.CorsAnalysisResult r = new CorsAnalyzer().analyze(root);
        assertTrue(r.hasCorsConfig());
        assertTrue(r.hasSpringCorsConfig());
        assertFalse(r.hasPermissiveOrigins());
        assertFalse(r.findings().stream().anyMatch(f -> "MISSING_CORS_CONFIG".equals(f.ruleId())));
        assertFalse(r.findings().stream().anyMatch(f -> "NO_CORS_CONFIGURATION".equals(f.ruleId())));
    }

    @Test
    void corsConfigurationSourceCountsAsConfig(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"),
                "import org.springframework.web.cors.*;\n" +
                "public class Cfg { public CorsConfigurationSource source(){ return null; } }\n");
        CorsAnalyzer.CorsAnalysisResult r = new CorsAnalyzer().analyze(root);
        assertTrue(r.hasCorsConfig());
        assertEquals(1, r.corsConfigClassCount());
        assertFalse(r.findings().stream().anyMatch(f -> "NO_CORS_CONFIGURATION".equals(f.ruleId())));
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
    void ignoresNonRelevantFiles(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("notes.txt"), "CorsConfiguration allowedOrigins");
        CorsAnalyzer.CorsAnalysisResult r = new CorsAnalyzer().analyze(root);
        assertEquals(0, r.corsConfigClassCount());
    }

    @Test
    void detectsCorsProperties(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "spring.web.cors.allowed-origins=*\n");
        CorsAnalyzer.CorsAnalysisResult r = new CorsAnalyzer().analyze(root);
        assertNotNull(r.findings());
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

    @Test
    void findingAndResultAccessorsFull() {
        CorsAnalyzer.CorsFinding high = new CorsAnalyzer.CorsFinding("H","High","fp","d","rec");
        CorsAnalyzer.CorsFinding med = new CorsAnalyzer.CorsFinding("M","Medium","fp","d","rec");
        CorsAnalyzer.CorsFinding low = new CorsAnalyzer.CorsFinding("L","Low","fp","d","rec");
        CorsAnalyzer.CorsAnalysisResult r = new CorsAnalyzer.CorsAnalysisResult(
                java.util.List.of(high, med, low), 1,2,3,true,true,true);
        assertEquals(3, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertFalse(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        CorsAnalyzer.CorsAnalysisResult empty = new CorsAnalyzer.CorsAnalysisResult(
                java.util.List.of(), 0,0,0,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
        assertFalse(empty.hasCorsConfig());
        assertFalse(empty.hasSpringCorsConfig());
        assertFalse(empty.hasPermissiveOrigins());
        assertEquals(0, empty.crossOriginClassCount());
        assertEquals(0, empty.corsConfigClassCount());
        assertEquals(0, empty.permissiveCorsFileCount());
    }

}
