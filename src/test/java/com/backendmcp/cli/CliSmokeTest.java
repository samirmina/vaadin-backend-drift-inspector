package com.backendmcp.cli;

import com.backendmcp.Main;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CliSmokeTest {

    @Test
    void testHelpOutput(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");
        Files.writeString(vaadinDir.resolve("View.java"), "package test; @Route(\"test\") public class View extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(out));
        try {
            int exitCode = new picocli.CommandLine(new Main()).execute("--help", "backend", "vaadin");
            assertEquals(0, exitCode);
            String output = out.toString();
            assertTrue(output.contains("Backend-Driven Drift & Cleanup Inspector"));
            assertTrue(output.contains("--incremental"));
            assertTrue(output.contains("--capability-map"));
            assertTrue(output.contains("--security-scan"));
            assertTrue(output.contains("--navigation"));
        } finally {
            System.setOut(originalOut);
        }
    }

    @Test
    void testVersionOutput(@TempDir Path tempDir) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(out));
        try {
            int exitCode = new picocli.CommandLine(new Main()).execute("--version");
            assertEquals(0, exitCode);
            assertTrue(out.toString().contains("1.0.0"));
        } finally {
            System.setOut(originalOut);
        }
    }

    @Test
    void testInvalidArguments(@TempDir Path tempDir) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(out)); // stderr capture not needed for this test
        try {
            int exitCode = new picocli.CommandLine(new Main()).execute("backend");
            assertNotEquals(0, exitCode);
        } finally {
            System.setOut(originalOut);
        }
    }
}