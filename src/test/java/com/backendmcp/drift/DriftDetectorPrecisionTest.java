package com.backendmcp.drift;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.DriftReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DriftDetectorPrecisionTest {

    @Test
    void precisionMinSeverityFiltersFindings(@TempDir Path backend, @TempDir Path vaadin) throws Exception {
        Files.createDirectories(backend.resolve("com/example"));
        Files.createDirectories(vaadin.resolve("com/example"));
        Files.writeString(backend.resolve("com/example/Api.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class Api { @GetMapping("/api/x") public String x(){ return "x"; } }
                """);
        Files.writeString(vaadin.resolve("com/example/MainView.java"), """
                package com.example;
                import com.vaadin.flow.component.grid.Grid;
                public class MainView { Grid<String> grid = new Grid<>(); }
                """);

        DriftInspectorConfig cfg = new DriftInspectorConfig();
        cfg.precision.minSeverity = "HIGH";
        DriftReport report = new DriftDetector(cfg).detect(backend, vaadin);
        assertTrue(report.structuralIssues().stream().noneMatch(i -> "MEDIUM".equals(i.getSeverity()) || "LOW".equals(i.getSeverity()) || "INFO".equals(i.getSeverity())));
    }

    @Test
    void precisionIncludeRuleIdsActsAsAllowList(@TempDir Path backend, @TempDir Path vaadin) throws Exception {
        Files.createDirectories(backend.resolve("com/example"));
        Files.createDirectories(vaadin.resolve("com/example"));
        Files.writeString(backend.resolve("com/example/Api.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class Api { @GetMapping("/api/x") public String x(){ return "x"; } }
                """);
        Files.writeString(vaadin.resolve("com/example/MainView.java"), """
                package com.example;
                import com.vaadin.flow.component.grid.Grid;
                public class MainView { Grid<String> grid = new Grid<>(); }
                """);

        DriftInspectorConfig cfg = new DriftInspectorConfig();
        cfg.precision.includeRuleIds = List.of("MISSING_UI_FEATURE");
        DriftReport report = new DriftDetector(cfg).detect(backend, vaadin);
        assertTrue(report.structuralIssues().isEmpty());
        assertFalse(report.missingUiForBackendFeatures().isEmpty());
        assertTrue(report.missingUiForBackendFeatures().stream().allMatch(f -> "MISSING_UI_FEATURE".equals(f.getRuleId())));
    }
}
