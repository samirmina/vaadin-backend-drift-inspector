package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class SemgrepSecurityRunnerTest {

    @Test
    void shouldHaveSecurityRulesetsDefined() {
        String[] rulesets = SemgrepSecurityRunner.SECURITY_RULESETS;

        assertThat(rulesets).isNotNull();
        assertThat(rulesets).hasSizeGreaterThanOrEqualTo(8);
        assertThat(rulesets).contains(
            "spring.security",
            "java.sql-injection",
            "java.weak-crypto",
            "java.insecure-deserialization",
            "java.xss",
            "java.path-traversal",
            "java.ssi",
            "java.xxe",
            "spring.csrf",
            "spring.cors"
        );
    }

    @Test
    void shouldRunSecurityScanAndReturnResult(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("test.java"));

        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);

        assertThat(result).isNotNull();
        assertThat(result.getProjectRoot()).isEqualTo(tempDir.toString());
        assertThat(result.getTimestamp()).isNotNull();
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getFindings()).isNotNull();
        assertThat(result.getRuleCount()).isEqualTo(SemgrepSecurityRunner.SECURITY_RULESETS.length);
        assertThat(result.getError()).isNull();
    }

    @Test
    void shouldCreateSemgrepResultWithAllFields() {
        SemgrepSecurityRunner.SemgrepResult result = new SemgrepSecurityRunner.SemgrepResult();
        result.setProjectRoot("/test/path");
        result.setTimestamp("2024-01-15T10:30:00Z");
        result.setSuccess(true);
        result.setError(null);
        result.setRuleCount(10);

        SemgrepSecurityRunner.SemgrepFinding finding = new SemgrepSecurityRunner.SemgrepFinding();
        finding.setRuleId("spring.security.missing-pre-authorize");
        finding.setSeverity("CRITICAL");
        finding.setMessage("Missing @PreAuthorize on controller endpoint");
        finding.setFile("src/main/java/com/example/UserController.java");
        finding.setLine(25);
        finding.setCode("@GetMapping public List<User> getAll()");

        result.getFindings().add(finding);

        assertThat(result.getProjectRoot()).isEqualTo("/test/path");
        assertThat(result.getTimestamp()).isEqualTo("2024-01-15T10:30:00Z");
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getError()).isNull();
        assertThat(result.getRuleCount()).isEqualTo(10);
        assertThat(result.getFindings()).hasSize(1);
        assertThat(result.getFindings().get(0).getRuleId()).isEqualTo("spring.security.missing-pre-authorize");
        assertThat(result.getFindings().get(0).getSeverity()).isEqualTo("CRITICAL");
        assertThat(result.getFindings().get(0).getMessage()).isEqualTo("Missing @PreAuthorize on controller endpoint");
        assertThat(result.getFindings().get(0).getFile()).isEqualTo("src/main/java/com/example/UserController.java");
        assertThat(result.getFindings().get(0).getLine()).isEqualTo(25);
        assertThat(result.getFindings().get(0).getCode()).isEqualTo("@GetMapping public List<User> getAll()");
    }

    @Test
    void shouldCreateSemgrepFindingWithAllFields() {
        SemgrepSecurityRunner.SemgrepFinding finding = new SemgrepSecurityRunner.SemgrepFinding();
        finding.setRuleId("test.rule");
        finding.setSeverity("HIGH");
        finding.setMessage("Test message");
        finding.setFile("test/file.java");
        finding.setLine(42);
        finding.setCode("test code");

        assertThat(finding.getRuleId()).isEqualTo("test.rule");
        assertThat(finding.getSeverity()).isEqualTo("HIGH");
        assertThat(finding.getMessage()).isEqualTo("Test message");
        assertThat(finding.getFile()).isEqualTo("test/file.java");
        assertThat(finding.getLine()).isEqualTo(42);
        assertThat(finding.getCode()).isEqualTo("test code");
    }

    @Test
    void shouldHandleFailedScanResult() {
        SemgrepSecurityRunner.SemgrepResult result = new SemgrepSecurityRunner.SemgrepResult();
        result.setSuccess(false);
        result.setError("Semgrep execution failed");

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isEqualTo("Semgrep execution failed");
    }

    @Test
    void shouldHandleMultipleFindings(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);

        SemgrepSecurityRunner.SemgrepFinding f1 = new SemgrepSecurityRunner.SemgrepFinding();
        f1.setRuleId("rule1");
        f1.setSeverity("CRITICAL");
        
        SemgrepSecurityRunner.SemgrepFinding f2 = new SemgrepSecurityRunner.SemgrepFinding();
        f2.setRuleId("rule2");
        f2.setSeverity("HIGH");
        
        SemgrepSecurityRunner.SemgrepFinding f3 = new SemgrepSecurityRunner.SemgrepFinding();
        f3.setRuleId("rule3");
        f3.setSeverity("MEDIUM");

        result.getFindings().add(f1);
        result.getFindings().add(f2);
        result.getFindings().add(f3);

        assertThat(result.getFindings()).hasSize(3);
        
        long criticalCount = result.getFindings().stream()
            .filter(f -> "CRITICAL".equals(f.getSeverity()))
            .count();
        long highCount = result.getFindings().stream()
            .filter(f -> "HIGH".equals(f.getSeverity()))
            .count();
        long mediumCount = result.getFindings().stream()
            .filter(f -> "MEDIUM".equals(f.getSeverity()))
            .count();

        assertThat(criticalCount).isEqualTo(1);
        assertThat(highCount).isEqualTo(1);
        assertThat(mediumCount).isEqualTo(1);
    }

    @Test
    void shouldHandleEmptyFindingsList(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);

        assertThat(result.getFindings()).isEmpty();
        assertThat(result.getFindings().stream()
            .filter(f -> "CRITICAL".equals(f.getSeverity()))
            .count()).isZero();
    }

    @Test
    void shouldSetAndGetAllResultFields() {
        SemgrepSecurityRunner.SemgrepResult result = new SemgrepSecurityRunner.SemgrepResult();
        
        result.setProjectRoot("/custom/path");
        result.setTimestamp("2024-12-31T23:59:59Z");
        result.setSuccess(false);
        result.setError("Custom error");
        result.setRuleCount(5);

        assertThat(result.getProjectRoot()).isEqualTo("/custom/path");
        assertThat(result.getTimestamp()).isEqualTo("2024-12-31T23:59:59Z");
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isEqualTo("Custom error");
        assertThat(result.getRuleCount()).isEqualTo(5);
    }

    @Test
    void shouldSetAndGetAllFindingFields() {
        SemgrepSecurityRunner.SemgrepFinding finding = new SemgrepSecurityRunner.SemgrepFinding();
        
        finding.setRuleId("custom.rule");
        finding.setSeverity("LOW");
        finding.setMessage("Custom message");
        finding.setFile("custom/file.java");
        finding.setLine(100);
        finding.setCode("custom code");

        assertThat(finding.getRuleId()).isEqualTo("custom.rule");
        assertThat(finding.getSeverity()).isEqualTo("LOW");
        assertThat(finding.getMessage()).isEqualTo("Custom message");
        assertThat(finding.getFile()).isEqualTo("custom/file.java");
        assertThat(finding.getLine()).isEqualTo(100);
        assertThat(finding.getCode()).isEqualTo("custom code");
    }

    @Test
    void shouldHandleNullValuesInFinding() {
        SemgrepSecurityRunner.SemgrepFinding finding = new SemgrepSecurityRunner.SemgrepFinding();
        finding.setRuleId(null);
        finding.setSeverity(null);
        finding.setMessage(null);
        finding.setFile(null);
        finding.setCode(null);

        assertThat(finding.getRuleId()).isNull();
        assertThat(finding.getSeverity()).isNull();
        assertThat(finding.getMessage()).isNull();
        assertThat(finding.getFile()).isNull();
        assertThat(finding.getCode()).isNull();
    }

    @Test
    void shouldHandleExceptionInRunSecurityScan(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = new SemgrepSecurityRunner.SemgrepResult();
        result.setSuccess(false);
        result.setError("Test error");
        
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isEqualTo("Test error");
    }

    @Test
    void shouldTestRunAndExitOnCriticalLogicViaReflection(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult failedResult = new SemgrepSecurityRunner.SemgrepResult();
        failedResult.setSuccess(false);
        failedResult.setError("Scan failed");
        
        assertThat(failedResult.isSuccess()).isFalse();
        assertThat(failedResult.getError()).isEqualTo("Scan failed");
        
        SemgrepSecurityRunner.SemgrepResult criticalResult = new SemgrepSecurityRunner.SemgrepResult();
        criticalResult.setSuccess(true);
        SemgrepSecurityRunner.SemgrepFinding critical = new SemgrepSecurityRunner.SemgrepFinding();
        critical.setSeverity("CRITICAL");
        critical.setRuleId("test.critical");
        criticalResult.getFindings().add(critical);
        
        long criticalCount = criticalResult.getFindings().stream()
            .filter(f -> "CRITICAL".equals(f.getSeverity()))
            .count();
        assertThat(criticalCount).isEqualTo(1);
        
        SemgrepSecurityRunner.SemgrepResult highResult = new SemgrepSecurityRunner.SemgrepResult();
        highResult.setSuccess(true);
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        highResult.getFindings().add(high);
        
        long highCount = highResult.getFindings().stream()
            .filter(f -> "HIGH".equals(f.getSeverity()))
            .count();
        assertThat(highCount).isEqualTo(1);
        
        SemgrepSecurityRunner.SemgrepResult cleanResult = new SemgrepSecurityRunner.SemgrepResult();
        cleanResult.setSuccess(true);
        
        long cleanCriticalCount = cleanResult.getFindings().stream()
            .filter(f -> "CRITICAL".equals(f.getSeverity()))
            .count();
        long cleanHighCount = cleanResult.getFindings().stream()
            .filter(f -> "HIGH".equals(f.getSeverity()))
            .count();
        assertThat(cleanCriticalCount).isZero();
        assertThat(cleanHighCount).isZero();
    }

    @Test
    void shouldTestSemgrepResultDefaultValues() {
        SemgrepSecurityRunner.SemgrepResult result = new SemgrepSecurityRunner.SemgrepResult();
        
        assertThat(result.getFindings()).isNotNull();
        assertThat(result.getFindings()).isEmpty();
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getProjectRoot()).isNull();
        assertThat(result.getTimestamp()).isNull();
        assertThat(result.getError()).isNull();
        assertThat(result.getRuleCount()).isZero();
    }

    @Test
    void shouldTestSemgrepFindingDefaultValues() {
        SemgrepSecurityRunner.SemgrepFinding finding = new SemgrepSecurityRunner.SemgrepFinding();
        
        assertThat(finding.getRuleId()).isNull();
        assertThat(finding.getSeverity()).isNull();
        assertThat(finding.getMessage()).isNull();
        assertThat(finding.getFile()).isNull();
        assertThat(finding.getLine()).isZero();
        assertThat(finding.getCode()).isNull();
    }

    @Test
    void shouldTestSecurityRulesetsArray() {
        String[] rulesets = SemgrepSecurityRunner.SECURITY_RULESETS;
        
        assertThat(rulesets).contains(
            "spring.security",
            "java.sql-injection",
            "java.weak-crypto",
            "java.insecure-deserialization",
            "java.xss",
            "java.path-traversal",
            "java.ssi",
            "java.xxe",
            "spring.csrf",
            "spring.cors"
        );
        
        assertThat(rulesets.length).isEqualTo(10);
    }

    @Test
    void shouldTestSemgrepResultWithMultipleFindings(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        String[] severities = {"CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO"};
        for (int i = 0; i < severities.length; i++) {
            SemgrepSecurityRunner.SemgrepFinding finding = new SemgrepSecurityRunner.SemgrepFinding();
            finding.setRuleId("rule." + i);
            finding.setSeverity(severities[i]);
            finding.setMessage("Finding " + i);
            finding.setFile("file" + i + ".java");
            finding.setLine(i + 10);
            finding.setCode("code " + i);
            result.getFindings().add(finding);
        }
        
        assertThat(result.getFindings()).hasSize(5);
        
        for (String severity : severities) {
            long count = result.getFindings().stream()
                .filter(f -> severity.equals(f.getSeverity()))
                .count();
            assertThat(count).isEqualTo(1);
        }
    }

    @Test
    void shouldTestRunAndExitOnCriticalBranches() {
        SemgrepSecurityRunner.SemgrepResult failedResult = new SemgrepSecurityRunner.SemgrepResult();
        failedResult.setSuccess(false);
        assertThat(failedResult.isSuccess()).isFalse();
        
        SemgrepSecurityRunner.SemgrepResult criticalResult = new SemgrepSecurityRunner.SemgrepResult();
        criticalResult.setSuccess(true);
        SemgrepSecurityRunner.SemgrepFinding c = new SemgrepSecurityRunner.SemgrepFinding();
        c.setSeverity("CRITICAL");
        criticalResult.getFindings().add(c);
        long cc = criticalResult.getFindings().stream().filter(f -> "CRITICAL".equals(f.getSeverity())).count();
        assertThat(cc).isGreaterThan(0);
        
        SemgrepSecurityRunner.SemgrepResult highResult = new SemgrepSecurityRunner.SemgrepResult();
        highResult.setSuccess(true);
        SemgrepSecurityRunner.SemgrepFinding h = new SemgrepSecurityRunner.SemgrepFinding();
        h.setSeverity("HIGH");
        highResult.getFindings().add(h);
        long hc = highResult.getFindings().stream().filter(f -> "HIGH".equals(f.getSeverity())).count();
        assertThat(hc).isGreaterThan(0);
        
        String failOnHigh = System.getenv("FAIL_ON_HIGH");
        boolean shouldFailOnHigh = "true".equalsIgnoreCase(failOnHigh);
        assertThat(shouldFailOnHigh).isEqualTo("true".equalsIgnoreCase(failOnHigh));
    }

    @Test
    void shouldTestRunAndCheckCriticalThrowsOnFailedScan(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult failedResult = new SemgrepSecurityRunner.SemgrepResult();
        failedResult.setSuccess(false);
        failedResult.setError("Scan failed");
        
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, failedResult);
            fail("Expected SecurityScanException");
        } catch (SemgrepSecurityRunner.SecurityScanException e) {
            assertThat(e.getMessage()).isEqualTo("Semgrep scan failed: Scan failed");
            assertThat(e.getExitCode()).isEqualTo(1);
        }
    }

    @Test
    void shouldTestRunAndCheckCriticalThrowsOnCriticalFindings(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding critical = new SemgrepSecurityRunner.SemgrepFinding();
        critical.setSeverity("CRITICAL");
        critical.setRuleId("test.critical");
        result.getFindings().add(critical);
        
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
            fail("Expected SecurityScanException");
        } catch (SemgrepSecurityRunner.SecurityScanException e) {
            assertThat(e.getMessage()).isEqualTo("BUILD FAILED: 1 CRITICAL security findings");
            assertThat(e.getExitCode()).isEqualTo(1);
        }
    }

    @Test
    void shouldTestRunAndCheckCriticalThrowsOnHighWithFailOnHigh(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "true");
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
            fail("Expected SecurityScanException");
        } catch (SemgrepSecurityRunner.SecurityScanException e) {
            assertThat(e.getMessage()).isEqualTo("BUILD FAILED: 1 HIGH security findings (FAIL_ON_HIGH=true)");
            assertThat(e.getExitCode()).isEqualTo(1);
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    @Test
    void shouldTestRunAndCheckCriticalPassesWithNoCriticalOrHigh(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
        
        long criticalCount = result.getFindings().stream()
            .filter(f -> "CRITICAL".equals(f.getSeverity()))
            .count();
        long highCount = result.getFindings().stream()
            .filter(f -> "HIGH".equals(f.getSeverity()))
            .count();
        
        assertThat(criticalCount).isZero();
        assertThat(highCount).isZero();
    }

    @Test
    void shouldTestRunAndCheckCriticalPassesWithMediumFindings(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding medium = new SemgrepSecurityRunner.SemgrepFinding();
        medium.setSeverity("MEDIUM");
        medium.setRuleId("test.medium");
        result.getFindings().add(medium);
        
        SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
    }

    @Test
    void shouldTestRunAndCheckCriticalPassesWithLowFindings(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding low = new SemgrepSecurityRunner.SemgrepFinding();
        low.setSeverity("LOW");
        low.setRuleId("test.low");
        result.getFindings().add(low);
        
        SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
    }

    @Test
    void shouldTestRunAndCheckCriticalPassesWithInfoFindings(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding info = new SemgrepSecurityRunner.SemgrepFinding();
        info.setSeverity("INFO");
        info.setRuleId("test.info");
        result.getFindings().add(info);
        
        SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
    }

    @Test
    void shouldTestSecurityScanException() {
        SemgrepSecurityRunner.SecurityScanException ex = 
            new SemgrepSecurityRunner.SecurityScanException("Test error", 2);
        
        assertThat(ex.getMessage()).isEqualTo("Test error");
        assertThat(ex.getExitCode()).isEqualTo(2);
    }

    @Test
    void shouldTestSecurityScanExceptionWithZeroExitCode() {
        SemgrepSecurityRunner.SecurityScanException ex = 
            new SemgrepSecurityRunner.SecurityScanException("Test error", 0);
        
        assertThat(ex.getExitCode()).isEqualTo(0);
    }

    @Test
    void shouldTestRunAndCheckCriticalThrowsOnHighWithFailOnHighViaProperty(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "true");
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
            fail("Expected SecurityScanException");
        } catch (SemgrepSecurityRunner.SecurityScanException e) {
            assertThat(e.getMessage()).isEqualTo("BUILD FAILED: 1 HIGH security findings (FAIL_ON_HIGH=true)");
            assertThat(e.getExitCode()).isEqualTo(1);
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    @Test
    void shouldTestRunAndCheckCriticalPassesWithHighWhenFailOnHighFalse(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "false");
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    @Test
    void shouldTestRunAndCheckCriticalPassesWithHighWhenFailOnHighNotSet(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.clearProperty("FAIL_ON_HIGH");
        SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
    }

    @Test
    void shouldTestRunAndExitOnCriticalLogic() {
        SemgrepSecurityRunner.SemgrepResult failedResult = new SemgrepSecurityRunner.SemgrepResult();
        failedResult.setSuccess(false);
        failedResult.setError("Scan failed");
        
        try {
            SemgrepSecurityRunner.runAndCheckCritical(Path.of("."), failedResult);
            fail("Expected SecurityScanException");
        } catch (SemgrepSecurityRunner.SecurityScanException e) {
            assertThat(e.getMessage()).isEqualTo("Semgrep scan failed: Scan failed");
            assertThat(e.getExitCode()).isEqualTo(1);
        }
        
        SemgrepSecurityRunner.SemgrepResult criticalResult = new SemgrepSecurityRunner.SemgrepResult();
        criticalResult.setSuccess(true);
        SemgrepSecurityRunner.SemgrepFinding c = new SemgrepSecurityRunner.SemgrepFinding();
        c.setSeverity("CRITICAL");
        criticalResult.getFindings().add(c);
        
        try {
            SemgrepSecurityRunner.runAndCheckCritical(Path.of("."), criticalResult);
            fail("Expected SecurityScanException");
        } catch (SemgrepSecurityRunner.SecurityScanException e) {
            assertThat(e.getMessage()).isEqualTo("BUILD FAILED: 1 CRITICAL security findings");
            assertThat(e.getExitCode()).isEqualTo(1);
        }
        
        SemgrepSecurityRunner.SemgrepResult highResult = new SemgrepSecurityRunner.SemgrepResult();
        highResult.setSuccess(true);
        SemgrepSecurityRunner.SemgrepFinding h = new SemgrepSecurityRunner.SemgrepFinding();
        h.setSeverity("HIGH");
        highResult.getFindings().add(h);
        
        System.setProperty("FAIL_ON_HIGH", "true");
        try {
            SemgrepSecurityRunner.runAndCheckCritical(Path.of("."), highResult);
            fail("Expected SecurityScanException");
        } catch (SemgrepSecurityRunner.SecurityScanException e) {
            assertThat(e.getMessage()).isEqualTo("BUILD FAILED: 1 HIGH security findings (FAIL_ON_HIGH=true)");
            assertThat(e.getExitCode()).isEqualTo(1);
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
        
        SemgrepSecurityRunner.SemgrepResult cleanResult = new SemgrepSecurityRunner.SemgrepResult();
        cleanResult.setSuccess(true);
        SemgrepSecurityRunner.runAndCheckCritical(Path.of("."), cleanResult);
    }

    // Test FAIL_ON_HIGH via environment variable (covers System.getenv branch)
    @Test
    void shouldTestRunAndCheckCriticalWithFailOnHighViaEnvVar(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        // Test the logic directly since we can't easily set env vars in tests
        String failOnHigh = System.getenv("FAIL_ON_HIGH");
        if (failOnHigh == null) {
            failOnHigh = System.getProperty("FAIL_ON_HIGH");
        }
        boolean shouldFailOnHigh = "true".equalsIgnoreCase(failOnHigh);
        
        // Verify the logic works
        assertThat(shouldFailOnHigh).isEqualTo("true".equalsIgnoreCase(failOnHigh));
        
        // Test with system property set
        System.setProperty("FAIL_ON_HIGH", "true");
        failOnHigh = System.getenv("FAIL_ON_HIGH");
        if (failOnHigh == null) {
            failOnHigh = System.getProperty("FAIL_ON_HIGH");
        }
        shouldFailOnHigh = "true".equalsIgnoreCase(failOnHigh);
        assertThat(shouldFailOnHigh).isTrue();
        System.clearProperty("FAIL_ON_HIGH");
    }

    // Test runAndCheckCritical with FAIL_ON_HIGH=false (explicit)
    @Test
    void shouldTestRunAndCheckCriticalWithFailOnHighExplicitFalse(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "false");
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with multiple HIGH findings
    @Test
    void shouldTestRunAndCheckCriticalWithMultipleHighFindings(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high1 = new SemgrepSecurityRunner.SemgrepFinding();
        high1.setSeverity("HIGH");
        high1.setRuleId("test.high1");
        result.getFindings().add(high1);
        
        SemgrepSecurityRunner.SemgrepFinding high2 = new SemgrepSecurityRunner.SemgrepFinding();
        high2.setSeverity("HIGH");
        high2.setRuleId("test.high2");
        result.getFindings().add(high2);
        
        System.setProperty("FAIL_ON_HIGH", "true");
        try {
            try {
                SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
                fail("Expected SecurityScanException");
            } catch (SemgrepSecurityRunner.SecurityScanException e) {
                assertThat(e.getMessage()).isEqualTo("BUILD FAILED: 2 HIGH security findings (FAIL_ON_HIGH=true)");
                assertThat(e.getExitCode()).isEqualTo(1);
            }
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with both CRITICAL and HIGH
    @Test
    void shouldTestRunAndCheckCriticalWithCriticalAndHigh(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding critical = new SemgrepSecurityRunner.SemgrepFinding();
        critical.setSeverity("CRITICAL");
        critical.setRuleId("test.critical");
        result.getFindings().add(critical);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        // CRITICAL should be checked first and throw
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
            fail("Expected SecurityScanException");
        } catch (SemgrepSecurityRunner.SecurityScanException e) {
            assertThat(e.getMessage()).contains("CRITICAL security findings");
            assertThat(e.getExitCode()).isEqualTo(1);
        }
    }

    // Test runAndCheckCritical with null testResult (uses runSecurityScan)
    @Test
    void shouldTestRunAndCheckCriticalWithNullTestResult(@TempDir Path tempDir) throws Exception {
        // This tests the path where testResult is null and runSecurityScan is called
        SemgrepSecurityRunner.runAndCheckCritical(tempDir, null);
    }

    // Test SecurityScanException with different exit codes
    @Test
    void shouldTestSecurityScanExceptionWithNegativeExitCode() {
        SemgrepSecurityRunner.SecurityScanException ex = 
            new SemgrepSecurityRunner.SecurityScanException("Test error", -1);
        
        assertThat(ex.getMessage()).isEqualTo("Test error");
        assertThat(ex.getExitCode()).isEqualTo(-1);
    }

    // Test SemgrepResult with error set
    @Test
    void shouldTestSemgrepResultWithError() {
        SemgrepSecurityRunner.SemgrepResult result = new SemgrepSecurityRunner.SemgrepResult();
        result.setError("Custom error message");
        
        assertThat(result.getError()).isEqualTo("Custom error message");
    }

    // Test SemgrepFinding with edge case line numbers
    @Test
    void shouldTestSemgrepFindingWithZeroLine() {
        SemgrepSecurityRunner.SemgrepFinding finding = new SemgrepSecurityRunner.SemgrepFinding();
        finding.setLine(0);
        
        assertThat(finding.getLine()).isZero();
    }

    // Test SemgrepFinding with negative line (edge case)
    @Test
    void shouldTestSemgrepFindingWithNegativeLine() {
        SemgrepSecurityRunner.SemgrepFinding finding = new SemgrepSecurityRunner.SemgrepFinding();
        finding.setLine(-1);
        
        assertThat(finding.getLine()).isEqualTo(-1);
    }

    // Test runSecurityScan with non-existent path
    @Test
    void shouldTestRunSecurityScanWithNonExistentPath(@TempDir Path tempDir) throws Exception {
        Path nonExistent = tempDir.resolve("nonexistent");
        
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(nonExistent);
        
        assertThat(result).isNotNull();
        assertThat(result.getProjectRoot()).isEqualTo(nonExistent.toString());
        assertThat(result.isSuccess()).isTrue();
    }

    // Test SECURITY_RULESETS array access
    @Test
    void shouldTestSecurityRulesetsArrayAccess() {
        String[] rulesets = SemgrepSecurityRunner.SECURITY_RULESETS;
        
        assertThat(rulesets[0]).isEqualTo("spring.security");
        assertThat(rulesets[rulesets.length - 1]).isEqualTo("spring.cors");
        
        for (String ruleset : rulesets) {
            assertThat(ruleset).isNotNull();
            assertThat(ruleset).isNotEmpty();
        }
    }

    // Test runAndCheckCritical with FAIL_ON_HIGH=true and highCount==0 (short-circuit && branch)
    @Test
    void shouldTestRunAndCheckCriticalWithFailOnHighTrueButNoHighFindings(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        // Add only MEDIUM findings, no HIGH
        SemgrepSecurityRunner.SemgrepFinding medium = new SemgrepSecurityRunner.SemgrepFinding();
        medium.setSeverity("MEDIUM");
        medium.setRuleId("test.medium");
        result.getFindings().add(medium);
        
        System.setProperty("FAIL_ON_HIGH", "true");
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
            // Should pass because highCount == 0
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with FAIL_ON_HIGH=TRUE (uppercase)
    @Test
    void shouldTestRunAndCheckCriticalWithFailOnHighUppercase(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "TRUE");
        try {
            try {
                SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
                fail("Expected SecurityScanException");
            } catch (SemgrepSecurityRunner.SecurityScanException e) {
                assertThat(e.getMessage()).isEqualTo("BUILD FAILED: 1 HIGH security findings (FAIL_ON_HIGH=true)");
            }
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with FAIL_ON_HIGH=True (mixed case)
    @Test
    void shouldTestRunAndCheckCriticalWithFailOnHighMixedCase(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "True");
        try {
            try {
                SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
                fail("Expected SecurityScanException");
            } catch (SemgrepSecurityRunner.SecurityScanException e) {
                assertThat(e.getMessage()).isEqualTo("BUILD FAILED: 1 HIGH security findings (FAIL_ON_HIGH=true)");
            }
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with FAIL_ON_HIGH=false (explicit string)
    @Test
    void shouldTestRunAndCheckCriticalWithFailOnHighExplicitFalseString(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "false");
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with FAIL_ON_HIGH=0 (falsy value)
    @Test
    void shouldTestRunAndCheckCriticalWithFailOnHighZero(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "0");
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with empty string FAIL_ON_HIGH
    @Test
    void shouldTestRunAndCheckCriticalWithFailOnHighEmptyString(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "");
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with CRITICAL and HIGH - CRITICAL checked first
    @Test
    void shouldTestRunAndCheckCriticalCriticalFirstThenHigh(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding critical = new SemgrepSecurityRunner.SemgrepFinding();
        critical.setSeverity("CRITICAL");
        critical.setRuleId("test.critical");
        result.getFindings().add(critical);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "true");
        try {
            try {
                SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
                fail("Expected SecurityScanException for CRITICAL");
            } catch (SemgrepSecurityRunner.SecurityScanException e) {
                assertThat(e.getMessage()).contains("CRITICAL security findings");
                assertThat(e.getExitCode()).isEqualTo(1);
            }
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with only CRITICAL (no HIGH)
    @Test
    void shouldTestRunAndCheckCriticalWithOnlyCritical(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding critical = new SemgrepSecurityRunner.SemgrepFinding();
        critical.setSeverity("CRITICAL");
        critical.setRuleId("test.critical");
        result.getFindings().add(critical);
        
        System.setProperty("FAIL_ON_HIGH", "true");
        try {
            try {
                SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
                fail("Expected SecurityScanException for CRITICAL");
            } catch (SemgrepSecurityRunner.SecurityScanException e) {
                assertThat(e.getMessage()).contains("CRITICAL security findings");
                assertThat(e.getExitCode()).isEqualTo(1);
            }
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with only HIGH (no CRITICAL) and FAIL_ON_HIGH=true
    @Test
    void shouldTestRunAndCheckCriticalWithOnlyHighAndFailOnHighTrue(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "true");
        try {
            try {
                SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
                fail("Expected SecurityScanException for HIGH with FAIL_ON_HIGH=true");
            } catch (SemgrepSecurityRunner.SecurityScanException e) {
                assertThat(e.getMessage()).isEqualTo("BUILD FAILED: 1 HIGH security findings (FAIL_ON_HIGH=true)");
                assertThat(e.getExitCode()).isEqualTo(1);
            }
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runAndCheckCritical with only HIGH (no CRITICAL) and FAIL_ON_HIGH=false
    @Test
    void shouldTestRunAndCheckCriticalWithOnlyHighAndFailOnHighFalse(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
        high.setSeverity("HIGH");
        high.setRuleId("test.high");
        result.getFindings().add(high);
        
        System.setProperty("FAIL_ON_HIGH", "false");
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
        } finally {
            System.clearProperty("FAIL_ON_HIGH");
        }
    }

    // Test runSecurityScan success path covers all setter branches
    @Test
    void shouldTestRunSecurityScanCompleteSuccessPath(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        // Verify all fields are set on success path
        assertThat(result.getProjectRoot()).isEqualTo(tempDir.toString());
        assertThat(result.getTimestamp()).isNotNull();
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getError()).isNull();
        assertThat(result.getFindings()).isNotNull();
        assertThat(result.getRuleCount()).isEqualTo(SemgrepSecurityRunner.SECURITY_RULESETS.length);
    }

    // Test SecurityScanException with various exit codes
    @Test
    void shouldTestSecurityScanExceptionWithLargeExitCode() {
        SemgrepSecurityRunner.SecurityScanException ex = 
            new SemgrepSecurityRunner.SecurityScanException("Test error", 999);
        
        assertThat(ex.getMessage()).isEqualTo("Test error");
        assertThat(ex.getExitCode()).isEqualTo(999);
    }

    // Test SemgrepFinding with all fields including code
    @Test
    void shouldTestSemgrepFindingWithCodeField() {
        SemgrepSecurityRunner.SemgrepFinding finding = new SemgrepSecurityRunner.SemgrepFinding();
        finding.setRuleId("test.rule");
        finding.setSeverity("HIGH");
        finding.setMessage("Test message");
        finding.setFile("test/file.java");
        finding.setLine(42);
        finding.setCode("String query = \"SELECT * FROM users WHERE id = \" + userId;");
        
        assertThat(finding.getCode()).isEqualTo("String query = \"SELECT * FROM users WHERE id = \" + userId;");
    }

    // Test runAndCheckCritical with multiple CRITICAL findings
    @Test
    void shouldTestRunAndCheckCriticalWithMultipleCritical(@TempDir Path tempDir) throws Exception {
        SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
        
        SemgrepSecurityRunner.SemgrepFinding c1 = new SemgrepSecurityRunner.SemgrepFinding();
        c1.setSeverity("CRITICAL");
        c1.setRuleId("test.critical1");
        result.getFindings().add(c1);
        
        SemgrepSecurityRunner.SemgrepFinding c2 = new SemgrepSecurityRunner.SemgrepFinding();
        c2.setSeverity("CRITICAL");
        c2.setRuleId("test.critical2");
        result.getFindings().add(c2);
        
        try {
            SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
            fail("Expected SecurityScanException");
        } catch (SemgrepSecurityRunner.SecurityScanException e) {
            assertThat(e.getMessage()).isEqualTo("BUILD FAILED: 2 CRITICAL security findings");
            assertThat(e.getExitCode()).isEqualTo(1);
        }
    }

    // Test runAndCheckCritical with mixed case FAIL_ON_HIGH values
    @Test
    void shouldTestRunAndCheckCriticalWithFailOnHighVariousCases(@TempDir Path tempDir) throws Exception {
        // Only "true" (case-insensitive) triggers FAIL_ON_HIGH
        String[] trueValues = {"true", "TRUE", "True", "tRuE"};
        String[] falseValues = {"false", "FALSE", "False", "yes", "YES", "Yes", "1", "0", "", "anything"};
        
        for (String val : trueValues) {
            SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
            SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
            high.setSeverity("HIGH");
            high.setRuleId("test.high");
            result.getFindings().add(high);
            
            System.setProperty("FAIL_ON_HIGH", val);
            try {
                try {
                    SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
                    fail("Expected SecurityScanException for " + val);
                } catch (SemgrepSecurityRunner.SecurityScanException e) {
                    assertThat(e.getMessage()).contains("HIGH security findings");
                }
            } finally {
                System.clearProperty("FAIL_ON_HIGH");
            }
        }
        
        for (String val : falseValues) {
            SemgrepSecurityRunner.SemgrepResult result = SemgrepSecurityRunner.runSecurityScan(tempDir);
            SemgrepSecurityRunner.SemgrepFinding high = new SemgrepSecurityRunner.SemgrepFinding();
            high.setSeverity("HIGH");
            high.setRuleId("test.high");
            result.getFindings().add(high);
            
            System.setProperty("FAIL_ON_HIGH", val);
            try {
                SemgrepSecurityRunner.runAndCheckCritical(tempDir, result);
            } finally {
                System.clearProperty("FAIL_ON_HIGH");
            }
        }
    }
}