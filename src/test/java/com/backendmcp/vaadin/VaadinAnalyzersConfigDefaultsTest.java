package com.backendmcp.vaadin;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VaadinAnalyzersConfigDefaultsTest {
    @TempDir Path tempDir;
    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER = new com.fasterxml.jackson.databind.ObjectMapper()
            .disable(com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS)
            .setVisibility(com.fasterxml.jackson.annotation.PropertyAccessor.FIELD, com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.ANY);

    private void assertDefaultPreserved(String fqcn) throws Exception {
        Class<?> cls = Class.forName(fqcn);
        Object analyzer = cls.getDeclaredConstructor().newInstance();
        Method noCfg = cls.getMethod("analyze", Path.class);
        Method withCfg = cls.getMethod("analyze", Path.class, DriftInspectorConfig.class);
        Object baseline = noCfg.invoke(analyzer, tempDir);
        Object withDefault = withCfg.invoke(analyzer, tempDir, new DriftInspectorConfig());
        assertNotNull(baseline);
        assertNotNull(withDefault);
        assertEquals(MAPPER.writeValueAsString(baseline), MAPPER.writeValueAsString(withDefault), fqcn);
    }

    @Test void defaultsPreserved() throws Exception {
        for (String c : List.of(
                "com.backendmcp.vaadin.NavigationAnalyzer",
                "com.backendmcp.vaadin.UserFlowAnalyzer",
                "com.backendmcp.vaadin.VaadinAccessibilityAnalyzer",
                "com.backendmcp.vaadin.VaadinLayoutAnalyzer",
                "com.backendmcp.vaadin.VaadinStyleAnalyzer")) {
            assertDefaultPreserved(c);
        }
    }
}
