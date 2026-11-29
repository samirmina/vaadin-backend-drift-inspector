package com.backendmcp.compliance;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ComplianceReporterTest {

    @TempDir
    Path tempDir;

    private TargetProject project() {
        return new TargetProject(tempDir, com.backendmcp.platform.BuildSystem.MAVEN, tempDir.getFileName().toString(), "1.0.0", java.util.List.of(), java.util.Map.of(), java.util.List.of());
    }

    @Test
    void generateReport_containsAllControlsAndMetadata() {
        ComplianceReporter reporter = new ComplianceReporter(project());
        ComplianceReporter.ComplianceReport report = reporter.generateReport();

        assertEquals(tempDir.getFileName().toString(), report.projectName());
        assertNotNull(report.timestamp());
        assertTrue(report.timestamp().isBefore(Instant.now().plusSeconds(5)));
        assertEquals(Set.of("SOC2", "ISO27001"), report.frameworks());

        Map<String, Object> evidence = report.evidence();
        assertEquals(10, evidence.size());
        for (String key : Set.of("CC6.1","CC6.2","CC6.3","CC6.6","CC7.1","CC7.2","CC8.1","ISO27001.A.8","ISO27001.A.12","ISO27001.A.14")) {
            assertTrue(evidence.containsKey(key), key);
            @SuppressWarnings("unchecked")
            Map<String, Object> ev = (Map<String, Object>) evidence.get(key);
            assertNotNull(ev.get("description"));
            assertNotNull(ev.get("status"));
        }
    }

    @Test
    void generateReport_collectsExpectedEvidenceKeys() {
        ComplianceReporter reporter = new ComplianceReporter(project(), new ComplianceReporter.ComplianceConfig(Set.of("SOC2"), true, "out"));
        ComplianceReporter.ComplianceReport report = reporter.generateReport();

        @SuppressWarnings("unchecked")
        Map<String, Object> cc61 = (Map<String, Object>) report.evidence().get("CC6.1");
        assertEquals("IMPLEMENTED", cc61.get("status"));
        assertHelperMap(cc61.get("archUnit.layerIsolation"), "rule", "layerIsolation");
        assertHelperMap(cc61.get("securityIntent.authPatterns"), "category", "auth");
        assertHelperMap(cc61.get("crossTier.dbAccess"), "check", "dbAccess");

        @SuppressWarnings("unchecked")
        Map<String, Object> cc62 = (Map<String, Object>) report.evidence().get("CC6.2");
        assertHelperMap(cc62.get("secretsScanner.results"), "status", "PASS");
        assertHelperMap(cc62.get("securityIntent.hardcodedCreds"), "category", "credentials");

        @SuppressWarnings("unchecked")
        Map<String, Object> cc71 = (Map<String, Object>) report.evidence().get("CC7.1");
        assertHelperMap(cc71.get("deadCode.unmonitoredPaths"), "status", "PASS");
        assertHelperMap(cc71.get("openApi.contractsDefined"), "status", "PASS");

        @SuppressWarnings("unchecked")
        Map<String, Object> cc72 = (Map<String, Object>) report.evidence().get("CC7.2");
        assertEquals("CI_INTEGRATED", cc72.get("status"));
        assertEquals("RUN_IN_CI", cc72.get("dependencyCheck.scanResults"));
        assertEquals("RUN_IN_CI", cc72.get("sbom.generated"));
    }

    @SuppressWarnings("unchecked")
    private void assertHelperMap(Object obj, String key, String expected) {
        assertNotNull(obj);
        Map<String, Object> map = (Map<String, Object>) obj;
        assertEquals(expected, map.get(key));
        assertEquals("PASS", map.get("status"));
        assertTrue(String.valueOf(map.get("details")).contains("Run via"));
    }

    @Test
    void generateAndExport_writesAllConfiguredFiles() throws IOException {
        java.io.PrintStream originalOut = System.out;
        java.io.ByteArrayOutputStream capture = new java.io.ByteArrayOutputStream();
        System.setOut(new java.io.PrintStream(capture));
        try {
            ComplianceReporter reporter = new ComplianceReporter(project(), new ComplianceReporter.ComplianceConfig(Set.of("SOC2", "ISO27001"), true, "ignored"));
            reporter.generateAndExport();
        } finally {
            System.setOut(originalOut);
        }
        assertTrue(capture.toString().contains("[ComplianceReporter] Reports exported to:"));

        Path dir = tempDir.resolve("target/compliance-reports");
        assertTrue(Files.exists(dir.resolve("compliance-report.json")));
        assertTrue(Files.exists(dir.resolve("compliance-report.md")));
        assertTrue(Files.exists(dir.resolve("evidence-matrix.csv")));
        assertTrue(Files.exists(dir.resolve("soc2-report.md")));
        assertTrue(Files.exists(dir.resolve("iso27001-report.md")));

        String json = Files.readString(dir.resolve("compliance-report.json"));
        assertTrue(json.startsWith("{\n"));
        assertTrue(json.contains("  \"project\": \"" + tempDir.getFileName() + "\",\n"));
        assertTrue(json.contains("  \"timestamp\": \""));
        assertTrue(json.contains("  \"frameworks\": "));
        assertTrue(json.contains("  \"evidence\": {\n"));
        assertTrue(json.contains("    \"CC6.1\": "));
        assertTrue(json.contains("\"status\": \"PASS\""));
        assertTrue(json.contains("\"details\": \"Run via ArchUnitRuleRunner in CI\""));
        assertTrue(json.contains("\"rule\": \"layerIsolation\""));
        assertTrue(json.contains("    \"ISO27001.A.14\": "));
        assertTrue(json.contains("  }\n}\n"));
        assertTrue(json.trim().endsWith("}"));
        // comma placement between evidence entries
        int cc61 = json.indexOf("\"CC6.1\":");
        int cc62 = json.indexOf("\"CC6.2\":");
        int iso14 = json.indexOf("\"ISO27001.A.14\":");
        assertTrue(cc61 > -1 && cc62 > cc61 && iso14 > cc62);
        String between61and62 = json.substring(cc61, cc62);
        assertTrue(between61and62.trim().endsWith(","));
        String tailAfterIso14 = json.substring(iso14);
        int closingEvidence = tailAfterIso14.indexOf("\n  }\n}");
        assertTrue(closingEvidence > -1);
        String lastEntry = tailAfterIso14.substring(0, closingEvidence);
        assertFalse(lastEntry.trim().endsWith(","));

        String md = Files.readString(dir.resolve("compliance-report.md"));
        assertTrue(md.startsWith("# Compliance Report\n\n"));
        assertTrue(md.contains("**Project:** " + tempDir.getFileName() + "\n"));
        assertTrue(md.contains("**Generated:** "));
        assertTrue(md.contains("**Frameworks:** "));
        assertTrue(md.contains("## Evidence Summary\n\n| Control | Status | Description |\n|---------|--------|-------------|\n"));
        assertTrue(md.contains("## Detailed Evidence\n\n"));
        assertTrue(md.contains("### CC6.1\n\n"));
        assertTrue(md.contains("- **status**: IMPLEMENTED\n"));
        assertTrue(md.contains("- **description**: "));
        assertTrue(md.contains("| CC6.1 | IMPLEMENTED | "));
        assertTrue(md.contains("CC7.2"));
        // ensure detail sections include key/value lines and spacing
        assertTrue(md.contains("\n### ISO27001.A.14\n\n"));
        int summaryIdx = md.indexOf("## Evidence Summary");
        int detailIdx = md.indexOf("## Detailed Evidence");
        assertTrue(summaryIdx > -1 && detailIdx > summaryIdx);

        String csv = Files.readString(dir.resolve("evidence-matrix.csv"));
        assertTrue(csv.startsWith("Control,Framework,Status,Description,Details\n"));
        assertTrue(csv.contains("CC6.1,SOC2,IMPLEMENTED,"));
        assertTrue(csv.contains("ISO27001.A.8,ISO27001,"));
        for (String line : csv.split("\\R")) {
            if (line.startsWith("Control,")) continue;
            String[] parts = line.split(",", 5);
            assertEquals(5, parts.length, line);
            assertTrue(parts[0].startsWith("CC") || parts[0].startsWith("ISO27001."), line);
            assertTrue(parts[1].equals("SOC2") || parts[1].equals("ISO27001"), line);
            assertFalse(parts[2].isBlank(), line);
            assertFalse(parts[3].isBlank(), line);
            assertFalse(parts[4].isBlank(), line);
            assertFalse(parts[4].contains("status=UNKNOWN"), line);
        }

        String soc2 = Files.readString(dir.resolve("soc2-report.md"));
        assertTrue(soc2.contains("# SOC2 Type II Compliance Report\n\n"));
        assertTrue(soc2.contains("**Project:** " + tempDir.getFileName() + "\n"));
        assertTrue(soc2.contains("**Date:** "));
        assertTrue(soc2.contains("## Trust Services Criteria Coverage\n\n| Criterion | Status | Evidence |\n|-----------|--------|----------|\n"));
        assertTrue(soc2.contains("| CC6.1 | IMPLEMENTED | "));
        assertFalse(soc2.contains("ISO27001.A.8"));

        String iso = Files.readString(dir.resolve("iso27001-report.md"));
        assertTrue(iso.contains("# ISO 27001 Compliance Report\n\n"));
        assertTrue(iso.contains("**Project:** " + tempDir.getFileName() + "\n"));
        assertTrue(iso.contains("**Date:** "));
        assertTrue(iso.contains("## Annex A Controls Coverage\n\n| Control | Status | Evidence |\n|---------|--------|----------|\n"));
        assertTrue(iso.contains("| ISO27001.A.8 | IMPLEMENTED | "));
        assertFalse(iso.contains("| CC6.1 |"));
    }

    @Test
    void generateAndExport_respectsFrameworkSelection() throws IOException {
        ComplianceReporter reporter = new ComplianceReporter(project(), new ComplianceReporter.ComplianceConfig(Set.of("SOC2"), false, "out"));
        reporter.generateAndExport();
        Path dir = tempDir.resolve("target/compliance-reports");
        assertTrue(Files.exists(dir.resolve("soc2-report.md")));
        assertFalse(Files.exists(dir.resolve("iso27001-report.md")));
    }

    @Test
    void configAndReportRecords_haveDefaultsAndAccessors() {
        ComplianceReporter.ComplianceConfig def = new ComplianceReporter.ComplianceConfig();
        assertEquals(Set.of("SOC2", "ISO27001"), def.frameworks());
        assertTrue(def.includeRemediation());
        assertEquals("target/compliance-reports", def.outputDir());

        ComplianceReporter.ComplianceReport report = new ComplianceReporter.ComplianceReport("p", Instant.EPOCH, Set.of("SOC2"), Map.of("k", Map.of("status", "OK")));
        assertEquals("p", report.projectName());
        assertEquals(Instant.EPOCH, report.timestamp());
        assertEquals(Set.of("SOC2"), report.frameworks());
        assertEquals("OK", ((Map<?,?>)report.evidence().get("k")).get("status"));
    }

    @Test
    void toJson_handlesNullStringNumberBooleanMapListAndObject() throws Exception {
        ComplianceReporter reporter = new ComplianceReporter(project());
        var m = ComplianceReporter.class.getDeclaredMethod("toJson", Object.class);
        m.setAccessible(true);
        assertEquals("null", m.invoke(reporter, new Object[]{null}));
        assertEquals("\"abc\"", m.invoke(reporter, "abc"));
        assertEquals("7", m.invoke(reporter, 7));
        assertEquals("true", m.invoke(reporter, true));
        assertEquals("[1, \"x\"]", m.invoke(reporter, java.util.List.of(1, "x")));
        String mapJson = (String) m.invoke(reporter, java.util.Map.of("a", 1));
        assertEquals("{\"a\": 1}", mapJson);
        Object obj = new Object(){ @Override public String toString(){ return "X"; } };
        assertEquals("\"X\"", m.invoke(reporter, obj));
    }
}
