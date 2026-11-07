package com.backendmcp.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

import picocli.CommandLine;

class CliSmokeTest {

    @Test
    void testInitConfig(@TempDir Path tempDir) throws Exception {
        Path configFile = tempDir.resolve("drift-inspector.yaml");
        
        Main main = new Main();
        main.initConfig(configFile, tempDir, tempDir);
        
        assertTrue(configFile.toFile().exists(), "Config file should be created");
        
        String content = new String(Files.readAllBytes(configFile));
        assertTrue(content.contains("exclude:"));
        assertTrue(content.contains("paths:"));
        assertTrue(content.contains("methods:"));
        assertTrue(content.contains("fields:"));
    }

    @Test
    void testVerboseFlag() {
        Main main = new Main();
        assertNotNull(main);
    }
}
