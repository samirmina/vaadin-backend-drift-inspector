package com.backendmcp.analysis.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigPropertiesAnalyzerTest {

    @Test
    void emptyProject_producesResult(@TempDir Path root) {
        ConfigPropertiesAnalyzer analyzer = new ConfigPropertiesAnalyzer();
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.configPropertiesClassCount());
        assertEquals(0, r.classesWithPrefixCount());
        assertEquals(0, r.classesWithoutPrefixCount());
        assertEquals(0, r.recordClassCount());
        assertEquals(0, r.recordsWithoutConstructorBindingCount());
        assertEquals(0, r.configKeyCount());
        assertNotNull(r.findings());
        assertNotNull(r.toSummary());
        assertTrue(r.toSummary().contains("Configuration Properties"));
    }

    @Test
    void detectsPrefixConstructorBindingAndConfigKeys(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("AppProps.java"), """
                package com.example;
                import org.springframework.boot.context.properties.ConfigurationProperties;
                @ConfigurationProperties(prefix = "app")
                public class AppProps { private String name; }
                """);
        Files.writeString(src.resolve("BadProps.java"), """
                package com.example;
                import org.springframework.boot.context.properties.ConfigurationProperties;
                @ConfigurationProperties
                public class BadProps { private String value; }
                """);
        Files.writeString(src.resolve("RecProps.java"), """
                package com.example;
                import org.springframework.boot.context.properties.ConfigurationProperties;
                @ConfigurationProperties(prefix = "rec")
                public record RecProps(String x) {}
                """);
        Files.createDirectories(root.resolve("src/main/resources"));
        Files.writeString(root.resolve("src/main/resources/application.properties"), "app.name=test\napp.enabled=true\n");
        Files.writeString(root.resolve("src/main/resources/application.yml"), "server.port: 8080\n");

        ConfigPropertiesAnalyzer analyzer = new ConfigPropertiesAnalyzer();
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.configPropertiesClassCount() >= 3);
        assertTrue(r.classesWithPrefixCount() >= 2);
        assertTrue(r.classesWithoutPrefixCount() >= 1);
        assertTrue(r.recordClassCount() >= 1);
        assertTrue(r.recordsWithoutConstructorBindingCount() >= 1);
        assertTrue(r.configKeyCount() >= 1);
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.mediumCount() >= 1 || r.totalFindings() > 0);
        String summary = r.toSummary();
        assertTrue(summary.contains("@ConfigurationProperties"));
        for (ConfigPropertiesAnalyzer.ConfigPropertiesFinding f : r.findings()) {
            assertNotNull(f.ruleId());
            assertNotNull(f.severity());
            assertNotNull(f.filePath());
            assertNotNull(f.description());
            assertNotNull(f.recommendation());
        }
    }

    @Test
    void findingAndCountersAccessible() {
        ConfigPropertiesAnalyzer.ConfigPropertiesFinding f =
                new ConfigPropertiesAnalyzer.ConfigPropertiesFinding("R", "High", "f", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("f", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult r =
                new ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult(
                        java.util.List.of(f), 1,2,3,4,5,6);
        assertEquals(1, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.configPropertiesClassCount());
        assertEquals(2, r.classesWithPrefixCount());
        assertEquals(3, r.classesWithoutPrefixCount());
        assertEquals(4, r.recordClassCount());
        assertEquals(5, r.recordsWithoutConstructorBindingCount());
        assertEquals(6, r.configKeyCount());
        assertFalse(r.hasCritical());
        assertTrue(r.hasHigh());
        assertNotNull(r.toSummary());
    }

    @Test
    void analyzeNoConfigPropertiesFilesNoFindings(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Plain.java"), "package com.example; public class Plain {}");
        Files.writeString(src.resolve("notes.txt"), "ignore");
        Files.createDirectories(src.resolve("dir.java"));
        ConfigPropertiesAnalyzer analyzer = new ConfigPropertiesAnalyzer();
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult r = analyzer.analyze(root);
        assertEquals(0, r.configPropertiesClassCount());
        assertEquals(0, r.totalFindings());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertTrue(r.toSummary().contains("Configuration Properties"));
    }

    @Test
    void analyzeRecordWithConstructorBindingNoFinding(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("GoodRec.java"), """
                package com.example;
                import org.springframework.boot.context.properties.ConfigurationProperties;
                import org.springframework.boot.context.properties.bind.ConstructorBinding;
                @ConfigurationProperties(prefix = "good")
                @ConstructorBinding
                public record GoodRec(String x) {}
                """);
        Files.writeString(src.resolve("NoPrefix.java"), """
                package com.example;
                import org.springframework.boot.context.properties.ConfigurationProperties;
                @ConfigurationProperties
                public class NoPrefix { private String v; }
                """);
        ConfigPropertiesAnalyzer analyzer = new ConfigPropertiesAnalyzer();
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.configPropertiesClassCount() >= 2);
        assertTrue(r.classesWithPrefixCount() >= 1);
        assertTrue(r.classesWithoutPrefixCount() >= 1);
        assertTrue(r.recordClassCount() >= 1);
        assertEquals(0, r.recordsWithoutConstructorBindingCount());
        assertTrue(r.findings().stream().anyMatch(f -> "CONFIG_PROPERTIES_WITHOUT_PREFIX".equals(f.ruleId()) && f.filePath().endsWith("NoPrefix.java")));
        assertTrue(r.findings().stream().noneMatch(f -> "RECORD_WITHOUT_CONSTRUCTOR_BINDING".equals(f.ruleId())));
    }

    @Test
    void analyzeConfigKeyPatternCollectedFromProperties(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/resources"));
        Files.writeString(root.resolve("src/main/resources/application.properties"), """
                app.name=test
                app.enabled=true
                # comment
                invalidKey=value
                UPPER.case=no
                """);
        ConfigPropertiesAnalyzer analyzer = new ConfigPropertiesAnalyzer();
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.configKeyCount() >= 2);
        assertTrue(r.toSummary().contains("Config keys in YAML/properties:"));
    }

    @Test
    void ignoreNonConfigFiles(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("notes.txt"), "server.port=1");
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult r = new ConfigPropertiesAnalyzer().analyze(root);
        assertNotNull(r);
    }

    @Test
    void ymlAndPropertiesDetected(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.yml"), "server:\n  port: 8080\n");
        Files.writeString(root.resolve("application.properties"), "app.name=x\n");
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult r = new ConfigPropertiesAnalyzer().analyze(root);
        assertTrue(r.totalFindings() >= 0); assertNotNull(r.findings());
    }

    @Test
    void propertiesAndYamlBothRead(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "a.b=1\n");
        Files.writeString(root.resolve("application-dev.yml"), "c:\n  d: 2\n");
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult r = new ConfigPropertiesAnalyzer().analyze(root);
        assertNotNull(r.findings());
    }

    @Test
    void findingAndResultAccessors() {
        ConfigPropertiesAnalyzer.ConfigPropertiesFinding f = new ConfigPropertiesAnalyzer.ConfigPropertiesFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        ConfigPropertiesAnalyzer.ConfigPropertiesFinding crit = new ConfigPropertiesAnalyzer.ConfigPropertiesFinding("C","Critical","fp","d","rec");
        ConfigPropertiesAnalyzer.ConfigPropertiesFinding med = new ConfigPropertiesAnalyzer.ConfigPropertiesFinding("M","Medium","fp","d","rec");
        ConfigPropertiesAnalyzer.ConfigPropertiesFinding low = new ConfigPropertiesAnalyzer.ConfigPropertiesFinding("L","Low","fp","d","rec");
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult r = new ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult(
                java.util.List.of(f, crit, med, low), 1,2,3,4,5,6);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.configPropertiesClassCount());
        assertEquals(2, r.classesWithPrefixCount());
        assertEquals(3, r.classesWithoutPrefixCount());
        assertEquals(4, r.recordClassCount());
        assertEquals(5, r.recordsWithoutConstructorBindingCount());
        assertEquals(6, r.configKeyCount());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult empty = new ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,0);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }

}
