package com.backendmcp.mcp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McpToolsConfigTest {
    @TempDir Path tempDir;

    @Test
    void toolWrapsLogicAndGate() throws Exception {
        ToolCallback ok = McpToolsConfig.tool("t","d","{}", args -> "ok");
        assertEquals("ok", ok.call("{}"));

        ToolCallback gated = McpToolsConfig.tool("t","d","{}", args -> "ok", args -> "blocked");
        assertEquals("blocked", gated.call("{}"));

        ToolCallback err = McpToolsConfig.tool("t","d","{}", args -> { throw new RuntimeException("boom"); });
        assertTrue(err.call("{}").contains("boom"));
    }

    @Test
    void resolveProjectRootAndCoverageGate() throws Exception {
        Path proj = tempDir.resolve("proj");
        Files.createDirectories(proj.resolve("target/site/jacoco"));
        Files.writeString(proj.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>a</artifactId><version>1</version></project>");
        Files.writeString(proj.resolve("target/site/jacoco/jacoco.xml"), """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?><!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
            <report name="t"><package name="c"><class name="c/C" sourcefilename="C.java"><method name="m" desc="()V" line="1"><counter type="METHOD" missed="0" covered="1"/><counter type="LINE" missed="0" covered="1"/></method><counter type="CLASS" missed="0" covered="1"/></class><sourcefile name="C.java"><line nr="1" mi="0" ci="1" mb="0" cb="0"/><counter type="LINE" missed="0" covered="1"/><counter type="METHOD" missed="0" covered="1"/><counter type="CLASS" missed="0" covered="1"/></sourcefile><counter type="LINE" missed="0" covered="1"/><counter type="METHOD" missed="0" covered="1"/><counter type="CLASS" missed="0" covered="1"/></package><counter type="LINE" missed="0" covered="1"/><counter type="METHOD" missed="0" covered="1"/><counter type="CLASS" missed="0" covered="1"/></report>
            """);
        assertEquals(proj.toAbsolutePath().normalize(), McpToolsConfig.resolveProjectRoot(Map.of("projectRoot", proj.toString())));
        assertNull(McpToolsConfig.coverageGateFromArgs(Map.of("projectRoot", proj.toString())));
        assertNull(McpToolsConfig.checkCoverageGate(proj));
    }
}
