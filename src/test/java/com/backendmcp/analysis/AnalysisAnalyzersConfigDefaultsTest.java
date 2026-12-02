package com.backendmcp.analysis;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnalysisAnalyzersConfigDefaultsTest {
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

    @Test void defaultsPreservedForSimplePathConfigAnalyzers() throws Exception {
        List<String> classes = List.of(
                "com.backendmcp.analysis.async.AsyncReactiveAnalyzer",
                "com.backendmcp.analysis.auditing.AuditingSoftDeleteAnalyzer",
                "com.backendmcp.analysis.backward.BackwardCompatibilityAnalyzer",
                "com.backendmcp.analysis.caching.CachingAnalyzer",
                "com.backendmcp.analysis.resilience.CircuitBreakerAnalyzer",
                "com.backendmcp.analysis.config.ConfigPropertiesAnalyzer",
                "com.backendmcp.analysis.db.DbMigrationAnalyzer",
                "com.backendmcp.analysis.dbpool.DbPoolAnalyzer",
                "com.backendmcp.analysis.dto.DtoEntityMappingAnalyzer",
                "com.backendmcp.analysis.exception.ExceptionHandlingAnalyzer",
                "com.backendmcp.analysis.fileupload.FileUploadAnalyzer",
                "com.backendmcp.analysis.health.HealthAnalyzer",
                "com.backendmcp.analysis.i18n.I18nAnalyzer",
                "com.backendmcp.analysis.logging.LoggingAnalyzer",
                "com.backendmcp.analysis.memory.MemoryLeakAnalyzer",
                "com.backendmcp.analysis.messaging.MessagingAnalyzer",
                "com.backendmcp.analysis.multitenancy.MultiTenancyAnalyzer",
                "com.backendmcp.analysis.pagination.PaginationSortingAnalyzer",
                "com.backendmcp.analysis.ratelimit.RateLimitingAnalyzer",
                "com.backendmcp.analysis.refactoring.RefactoringSuggestionAnalyzer",
                "com.backendmcp.analysis.response.ResponseStandardAnalyzer",
                "com.backendmcp.analysis.retry.RetryTimeoutAnalyzer",
                "com.backendmcp.analysis.scheduled.ScheduledTasksAnalyzer",
                "com.backendmcp.analysis.session.SessionCsrfAnalyzer",
                "com.backendmcp.analysis.threading.ThreadPoolAnalyzer",
                "com.backendmcp.analysis.tracing.DistributedTracingAnalyzer",
                "com.backendmcp.analysis.websocket.WebSocketAnalyzer",
                "com.backendmcp.analysis.infrastructure.DockerfileK8sAnalyzer",
                "com.backendmcp.analysis.interceptors.InterceptorsFiltersAnalyzer"
        );
        for (String c : classes) assertDefaultPreserved(c);
    }
}
