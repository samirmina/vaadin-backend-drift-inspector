package com.backendmcp.drift;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.DriftReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DriftDetectorConfigTest {

    @Test
    void defaultConfigProducesSchemaV2AndRuns(@TempDir Path root) throws Exception {
        Path backend = root.resolve("backend");
        Path vaadin = root.resolve("vaadin");
        Files.createDirectories(backend);
        Files.createDirectories(vaadin);
        Files.writeString(backend.resolve("A.java"), "class A {}");
        Files.writeString(vaadin.resolve("V.java"), "class V {}");

        DriftReport report = new DriftDetector(new DriftInspectorConfig()).detect(backend, vaadin);
        assertEquals("2.0", report.schemaVersion());
        assertNotNull(report.summary());
    }

    @Test
    void nullPrecisionBehavesLikeDefault(@TempDir Path root) throws Exception {
        Path backend = root.resolve("backend");
        Path vaadin = root.resolve("vaadin");
        Files.createDirectories(backend);
        Files.createDirectories(vaadin);
        Files.writeString(backend.resolve("A.java"), "class A {}");

        DriftInspectorConfig cfg = new DriftInspectorConfig();
        DriftReport a = new DriftDetector(cfg).detect(backend, vaadin);
        cfg.precision = null;
        DriftReport b = new DriftDetector(cfg).detect(backend, vaadin);
        assertEquals(a.schemaVersion(), b.schemaVersion());
        assertEquals(a.summary().getTotalOrphanedBindings(), b.summary().getTotalOrphanedBindings());
    }
}
