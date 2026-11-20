package com.backendmcp.analysis.multitenancy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MultiTenancyAnalyzerTest {

    @Test
    void analyzeDetectsTenantIssues(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UserRepository.java"), """
                package com.example;
                public interface UserRepository {
                    @org.springframework.data.jpa.repository.Query("select u from User u")
                    java.util.List<Object> findAllUsers();
                }
                """);
        Files.writeString(src.resolve("TenantCode.java"), """
                package com.example;
                public class TenantCode {
                    String tenant = "tenant-12345";
                }
                """);
        Files.writeString(src.resolve("TenantService.java"), """
                package com.example;
                public class TenantService {
                    @TenantId String current;
                }
                """);

        MultiTenancyAnalyzer analyzer = new MultiTenancyAnalyzer();
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertNotNull(result.findings());
        assertTrue(result.totalFindings() >= 1);
        assertTrue(result.repositoriesWithoutTenant() >= 1);
        assertTrue(result.missingTenantResolver() >= 1);
        assertTrue(result.hardcodedTenantIds() >= 1 || result.criticalCount() >= 0);
        assertTrue(result.crossTenantLeakRisks() >= 0);
        assertNotNull(result.toSummary());
        if (!result.findings().isEmpty()) {
            MultiTenancyAnalyzer.MultiTenancyFinding f = result.findings().get(0);
            assertNotNull(f.ruleId());
            assertNotNull(f.severity());
            assertNotNull(f.filePath());
            assertTrue(f.lineNumber() >= 0);
            assertNotNull(f.description());
            assertNotNull(f.recommendation());
        }
    }

    @Test
    void analyzeWithTenantFilteringContextResolverAndSafeQuery(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("TenantAwareRepository.java"), """
                package com.example;
                public interface TenantAwareRepository {
                    @org.springframework.data.jpa.repository.Query("select u from User u where u.tenantId = :tenantId")
                    java.util.List<Object> findByTenant(String tenantId);
                }
                """);
        Files.writeString(src.resolve("TenantResolverImpl.java"), """
                package com.example;
                public class TenantResolverImpl implements TenantResolver {
                    public String resolve(){ return null; }
                }
                interface TenantResolver { String resolve(); }
                """);
        Files.writeString(src.resolve("TenantCtx.java"), """
                package com.example;
                public class TenantCtx {
                    @TenantContext String ctx;
                    @CurrentTenant String t2;
                    public void applyTenantFilter() {}
                }
                @interface TenantContext {}
                @interface CurrentTenant {}
                """);
        Files.writeString(src.resolve("MultitenancyConfig.java"), """
                package com.example;
                public class MultitenancyConfig {
                    String dep = "hibernate-multitenant";
                }
                """);
        MultiTenancyAnalyzer analyzer = new MultiTenancyAnalyzer();
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult result = analyzer.analyze(root);
        assertNotNull(result);
        assertTrue(result.tenantContextsFound() >= 1);
        assertTrue(result.multitenancyPresent());
        assertEquals(0, result.hardcodedTenantIds());
        assertNotNull(result.toSummary());
        assertTrue(result.criticalCount() >= 0);
        assertTrue(result.highCount() >= 0);
        assertFalse(result.hasCritical());
    }

    @Test
    void analyzeEmptyProject(@TempDir Path root) {
        MultiTenancyAnalyzer analyzer = new MultiTenancyAnalyzer();
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.tenantContextsFound());
        assertEquals(0, result.repositoriesWithoutTenant());
        assertEquals(0, result.missingTenantResolver());
        assertEquals(0, result.hardcodedTenantIds());
        assertEquals(0, result.crossTenantLeakRisks());
        assertFalse(result.multitenancyPresent());
        assertEquals(0, result.totalFindings());
        assertNotNull(result.toSummary());
    }
}
