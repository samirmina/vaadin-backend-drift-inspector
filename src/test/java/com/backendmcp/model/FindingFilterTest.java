package com.backendmcp.model;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class FindingFilterTest {
    @Test
    void filtersBySeverityConfidenceAndRuleId() {
        DriftInspectorConfig cfg = DriftInspectorConfig.defaults();
        cfg.precision.minSeverity = "HIGH";
        cfg.precision.minConfidence = "MEDIUM";
        cfg.precision.excludeRuleIds = List.of("DROP_ME");

        MissingUiFeature high = new MissingUiFeature("C","m","GET /x","T","HIGH","HIGH","KEEP",List.of(),java.util.Map.of());
        MissingUiFeature low = new MissingUiFeature("C","m","GET /y","T","LOW","HIGH","KEEP",List.of(),java.util.Map.of());
        MissingUiFeature lowConf = new MissingUiFeature("C","m","GET /z","T","HIGH","LOW","KEEP",List.of(),java.util.Map.of());
        MissingUiFeature excluded = new MissingUiFeature("C","m","GET /w","T","HIGH","HIGH","DROP_ME",List.of(),java.util.Map.of());

        var out = FindingFilter.filter(List.of(high, low, lowConf, excluded),
                MissingUiFeature::getSeverity, MissingUiFeature::getConfidence, MissingUiFeature::getRuleId, cfg);
        assertEquals(1, out.size());
        assertEquals("GET /x", out.get(0).getEndpoint());
    }

    @Test
    void includeRuleIdsActsAsAllowList() {
        DriftInspectorConfig cfg = DriftInspectorConfig.defaults();
        cfg.precision.includeRuleIds = List.of("ALLOW");
        assertTrue(FindingFilter.include("HIGH","HIGH","ALLOW", cfg));
        assertFalse(FindingFilter.include("HIGH","HIGH","OTHER", cfg));
    }
}
