package com.backendmcp.security;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SecurityIntentAnalyzerConfigTest {

    @Test
    void defaultConfigPreservesBehavior(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("C.java"), "class C { void m(){ String p=\"password=abc\"; } }");
        SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(root, false);
        SecurityIntentReport baseline = analyzer.analyze(root);
        SecurityIntentReport withDefault = analyzer.analyze(root, new DriftInspectorConfig());
        assertEquals(baseline.getFindings().size(), withDefault.getFindings().size());
    }

    @Test
    void precisionConfigFiltersFindings(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("C.java"), "class C { void m(){ String p=\"password=abc\"; } }");
        DriftInspectorConfig cfg = new DriftInspectorConfig();
        cfg.precision.minSeverity = "CRITICAL";
        SecurityIntentReport filtered = new SecurityIntentAnalyzer(root, false).analyze(root, cfg);
        assertTrue(filtered.getFindings().stream().allMatch(f -> f.getSeverity() == SecuritySeverity.CRITICAL));
    }
}
