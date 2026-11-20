package com.backendmcp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MainLoggingModeTest {

    @Test
    void shouldSilenceByDefaultForStdio() {
        assertTrue(Main.shouldSilenceConsoleLogging(new String[]{}));
    }

    @Test
    void shouldNotSilenceWhenStdioExplicitlyDisabled() {
        assertFalse(Main.shouldSilenceConsoleLogging(new String[]{"--mcp.stdio.enabled=false"}));
    }

    @Test
    void shouldNotSilenceForServletWebApplicationType() {
        assertFalse(Main.shouldSilenceConsoleLogging(new String[]{"--spring.main.web-application-type=servlet"}));
    }

    @Test
    void shouldSilenceWhenWebApplicationTypeNone() {
        assertTrue(Main.shouldSilenceConsoleLogging(new String[]{"--spring.main.web-application-type=none"}));
    }
}
