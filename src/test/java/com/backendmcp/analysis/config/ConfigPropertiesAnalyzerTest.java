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
}
