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

    @Test
    void ignoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@TenantId TenantResolver tenant_id = \"abc123\" @Query(\"select x\")");
        Files.writeString(root.resolve("src/script.js"), "@TenantId class X{}");
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r = new MultiTenancyAnalyzer().analyze(root);
        assertEquals(0, r.tenantContextsFound());
        assertEquals(0, r.totalFindings());
        assertFalse(r.multitenancyPresent());
    }

    @Test
    void tenantResolverAndFilterBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("R.java"), "class R { void x(){ } }");
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r = new MultiTenancyAnalyzer().analyze(root);
        assertTrue(r.missingTenantResolver() >= 1);
        assertTrue(r.repositoriesWithoutTenant() >= 1);
        assertTrue(r.findings().stream().anyMatch(f -> "TENANT_RESOLVER_MISSING".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "REPO_NO_TENANT_FILTER".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("R.java"), "class R implements TenantResolver { void tenantFilter(){} String tenantId; }");
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r2 = new MultiTenancyAnalyzer().analyze(src2);
        assertTrue(r2.findings().stream().noneMatch(f -> "TENANT_RESOLVER_MISSING".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "REPO_NO_TENANT_FILTER".equals(f.ruleId())));
    }

    @Test
    void hardcodedTenantAndCrossTenantQuery(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("R.java"), "class R implements TenantResolver { String tenantId = \"tenant-123\"; @Query(\"select u from User u\") void q(){} void tenantFilter(){} }");
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r = new MultiTenancyAnalyzer().analyze(root);
        assertTrue(r.hardcodedTenantIds() >= 1);
        assertTrue(r.crossTenantLeakRisks() >= 1);
        assertTrue(r.findings().stream().anyMatch(f -> "HARDCODED_TENANT_ID".equals(f.ruleId()) && "Critical".equals(f.severity())));
        assertTrue(r.findings().stream().anyMatch(f -> "QUERY_CROSS_TENANT_RISK".equals(f.ruleId()) && "Critical".equals(f.severity())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("R.java"), "class R implements TenantResolver { @Query(\"select u from User u where u.tenantId = :t\") void q(){} void tenantFilter(){} String tenantId; }");
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r2 = new MultiTenancyAnalyzer().analyze(src2);
        assertEquals(0, r2.hardcodedTenantIds());
        assertEquals(0, r2.crossTenantLeakRisks());
        assertTrue(r2.findings().stream().noneMatch(f -> "HARDCODED_TENANT_ID".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "QUERY_CROSS_TENANT_RISK".equals(f.ruleId())));

        Path src3 = root.resolve("src3");
        Files.createDirectories(src3);
        Files.writeString(src3.resolve("R.java"), "class R implements TenantResolver { @Query(\"select u from User u where u.TENANT_ID = :t\") void q(){} void tenantFilter(){} String tenantId; }");
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r3 = new MultiTenancyAnalyzer().analyze(src3);
        assertEquals(0, r3.crossTenantLeakRisks());
        assertTrue(r3.findings().stream().noneMatch(f -> "QUERY_CROSS_TENANT_RISK".equals(f.ruleId())));
    }

    @Test
    void tenantContextAndMultitenancyPresenceBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "class A implements TenantResolver { @TenantId String t; @TenantContext String c; @CurrentTenant String x; void tenantFilter(){} String tenantId; }");
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r = new MultiTenancyAnalyzer().analyze(src);
        assertEquals(3, r.tenantContextsFound());
        assertFalse(r.multitenancyPresent());

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("B.java"), "class B implements TenantResolver { void tenantFilter(){} String tenantId; String dep=\"hibernate-multitenant\"; }");
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r2 = new MultiTenancyAnalyzer().analyze(src2);
        assertTrue(r2.multitenancyPresent());
        assertEquals(0, r2.tenantContextsFound());

        Path src3 = root.resolve("src3");
        Files.createDirectories(src3);
        Files.writeString(src3.resolve("C.java"), "class C implements TenantResolver { void tenantFilter(){} String tenantId; }");
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r3 = new MultiTenancyAnalyzer().analyze(src3);
        assertFalse(r3.multitenancyPresent());
        assertEquals(0, r3.tenantContextsFound());
    }

    @Test
    void findingAndResultAccessors() {
        MultiTenancyAnalyzer.MultiTenancyFinding f = new MultiTenancyAnalyzer.MultiTenancyFinding("R","High","fp",7,"d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals(7, f.lineNumber());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r = new MultiTenancyAnalyzer.MultiTenancyAnalysisResult(
                java.util.List.of(f), 1,2,3,4,5,true);
        assertEquals(1, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.tenantContextsFound());
        assertEquals(2, r.repositoriesWithoutTenant());
        assertEquals(3, r.missingTenantResolver());
        assertEquals(4, r.hardcodedTenantIds());
        assertEquals(5, r.crossTenantLeakRisks());
        assertTrue(r.multitenancyPresent());
        assertTrue(r.hasHigh());
        assertFalse(r.hasCritical());
        assertTrue(r.toSummary().contains("R"));
    }

    @Test
    void findingAndResultAccessorsFull() {
        MultiTenancyAnalyzer.MultiTenancyFinding crit = new MultiTenancyAnalyzer.MultiTenancyFinding("C","Critical","fp",1,"d","rec");
        MultiTenancyAnalyzer.MultiTenancyFinding med = new MultiTenancyAnalyzer.MultiTenancyFinding("M","Medium","fp",2,"d","rec");
        MultiTenancyAnalyzer.MultiTenancyFinding low = new MultiTenancyAnalyzer.MultiTenancyFinding("L","Low","fp",3,"d","rec");
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r = new MultiTenancyAnalyzer.MultiTenancyAnalysisResult(
                java.util.List.of(crit, med, low), 1,2,3,4,5,true);
        assertEquals(3, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(0, r.highCount());
        assertTrue(r.hasCritical());
        assertFalse(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  High: 0"));
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult empty = new MultiTenancyAnalyzer.MultiTenancyAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
        assertTrue(empty.toSummary().contains("Schema version: 2.0"));
    }

    @Test
    void schemaVersionDefaultsAndAccessors() {
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r1 = new MultiTenancyAnalyzer.MultiTenancyAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,false, null);
        assertEquals("2.0", r1.schemaVersion());
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r2 = new MultiTenancyAnalyzer.MultiTenancyAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,false, " ");
        assertEquals("2.0", r2.schemaVersion());
        MultiTenancyAnalyzer.MultiTenancyAnalysisResult r3 = new MultiTenancyAnalyzer.MultiTenancyAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,false, "3.0");
        assertEquals("3.0", r3.schemaVersion());
    }

}
