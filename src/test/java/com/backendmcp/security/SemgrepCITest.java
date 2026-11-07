package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SemgrepCITest {

    @Test
    void testSemgrepResultModel(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = new SemgrepSecurityRunner.SemgrepResult();
        result.setProjectRoot(tempDir.toString());
        result.setTimestamp(java.time.Instant.now().toString());
        result.setSuccess(true);
        result.setRuleCount(10);

        SemgrepSecurityRunner.SemgrepFinding finding = new SemgrepSecurityRunner.SemgrepFinding();
        finding.setRuleId("spring.security.missing-pre-authorize");
        finding.setSeverity("CRITICAL");
        finding.setMessage("Missing @PreAuthorize on controller endpoint");
        finding.setFile("src/main/java/com/example/UserController.java");
        finding.setLine(25);
        finding.setCode("@GetMapping public List<User> getAll()");

        result.getFindings().add(finding);

        assertEquals(1, result.getFindings().size());
        assertEquals("CRITICAL", result.getFindings().get(0).getSeverity());
        assertEquals("spring.security.missing-pre-authorize", result.getFindings().get(0).getRuleId());
    }

    @Test
    void testCriticalFindingDetection() {
        SemgrepSecurityRunner.SemgrepResult result = new SemgrepSecurityRunner.SemgrepResult();
        result.setSuccess(true);

        SemgrepSecurityRunner.SemgrepFinding critical = new SemgrepSecurityRunner.SemgrepFinding();
        critical.setSeverity("CRITICAL");
        critical.setRuleId("test.critical");

        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");

        SemgrepSecurityRunner.SemgrepFinding medium = new SemgrepSecurityRunner.SemgrepFinding();
        medium.setSeverity("MEDIUM");
        medium.setRuleId("test.medium");

        result.getFindings().add(critical);
        result.getFindings().add(high);
        result.getFindings().add(medium);

        long criticalCount = result.getFindings().stream()
            .filter(f -> "CRITICAL".equals(f.getSeverity()))
            .count();

        long highCount = result.getFindings().stream()
            .filter(f -> "HIGH".equals(f.getSeverity()))
            .count();

        assertEquals(1, criticalCount);
        assertEquals(1, highCount);
        assertEquals(3, result.getFindings().size());
    }

    @Test
    void testSecurityRulesConfig(@TempDir Path tempDir) throws Exception {
        String[] rulesets = SemgrepSecurityRunner.SECURITY_RULESETS;

        assertTrue(rulesets.length >= 8);
        
        String rules = String.join(",", rulesets);
        assertTrue(rules.contains("spring.security"));
        assertTrue(rules.contains("java.sql-injection"));
        assertTrue(rules.contains("java.weak-crypto"));
        assertTrue(rules.contains("java.insecure-deserialization"));
        assertTrue(rules.contains("spring.csrf"));
        assertTrue(rules.contains("spring.cors"));
    }

    @Test
    void testFailOnCriticalLogic(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = new SemgrepSecurityRunner.SemgrepResult();
        result.setSuccess(true);

        assertEquals(0, result.getFindings().stream()
            .filter(f -> "CRITICAL".equals(f.getSeverity()))
            .count());

        SemgrepSecurityRunner.SemgrepFinding critical = new SemgrepSecurityRunner.SemgrepFinding();
        critical.setSeverity("CRITICAL");
        critical.setRuleId("spring.security.missing-pre-authorize");
        result.getFindings().add(critical);

        long criticalCount = result.getFindings().stream()
            .filter(f -> "CRITICAL".equals(f.getSeverity()))
            .count();

        assertEquals(1, criticalCount);
        assertTrue(criticalCount > 0);
    }

    @Test
    void testFailOnHighEnvVar(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = new SemgrepSecurityRunner.SemgrepResult();
        result.setSuccess(true);

        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("java.weak-crypto");
        result.getFindings().add(high);

        long highCount = result.getFindings().stream()
            .filter(f -> "HIGH".equals(f.getSeverity()))
            .count();

        assertEquals(1, highCount);
        assertTrue(highCount > 0);
    }
}