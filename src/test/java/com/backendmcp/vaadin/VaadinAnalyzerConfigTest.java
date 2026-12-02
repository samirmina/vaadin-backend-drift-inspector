package com.backendmcp.vaadin;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinAnalyzerConfigTest {

    @Test
    void defaultConfigPreservesAnalysis(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("MainView.java"), """
                import com.vaadin.flow.router.Route;
                @Route("")
                public class MainView {}
                """);
        VaadinAnalyzer analyzer = new VaadinAnalyzer();
        VaadinModel baseline = analyzer.analyze(root);
        VaadinModel withDefault = analyzer.analyze(root, new DriftInspectorConfig());
        assertEquals(baseline.views().size(), withDefault.views().size());
        assertEquals(baseline.views().get(0).viewClass(), withDefault.views().get(0).viewClass());
    }
}
