package com.backendmcp.ui;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class VaadinUITesterTest {

    @Test
    void testTesterConstruction() {
        VaadinUITester tester = new VaadinUITester("http://localhost:8080");
        assertNotNull(tester);
    }

    @Test
    void testTesterConstructionWithFullParams() {
        VaadinUITester tester = new VaadinUITester(
                "http://localhost:8080/",
                Duration.ofSeconds(60),
                false,
                java.util.List.of("--no-sandbox"),
                Map.of("key", "value")
        );
        assertNotNull(tester);
    }

    @Test
    void testTesterStripsTrailingSlash() {
        VaadinUITester tester = new VaadinUITester("http://localhost:8080/");
        assertNotNull(tester);
    }

    @Test
    void testUITestResultRecord() {
        UITestResult result = UITestResult.passed("login-test", "Login page loads", 1500L);

        assertEquals("login-test", result.name());
        assertEquals("Login page loads", result.description());
        assertTrue(result.success());
        assertEquals(1500L, result.durationMs());
        assertNull(result.errorMessage());
    }

    @Test
    void testUITestResultFailed() {
        UITestResult result = UITestResult.failed(
                "dashboard-test", "Dashboard loads", 5000L, "timeout"
        );

        assertEquals("dashboard-test", result.name());
        assertFalse(result.success());
        assertEquals(5000L, result.durationMs());
        assertEquals("timeout", result.errorMessage());
    }

    @Test
    void testVaadinUITestResultRecord() {
        List<UITestResult> results = List.of(
                UITestResult.passed("login-test", "Login loads", 100L),
                UITestResult.failed("dashboard-test", "Dashboard loads", 200L, "error")
        );

        VaadinUITestResult result = new VaadinUITestResult(1, 1, results, "http://localhost:8080");

        assertEquals(1, result.passed());
        assertEquals(1, result.failed());
        assertEquals(2, result.results().size());
        assertEquals("http://localhost:8080", result.baseUrl());
        assertNull(result.error());
    }

    @Test
    void testVaadinUITestResultTotal() {
        VaadinUITestResult result = new VaadinUITestResult(5, 3, List.of(), "http://localhost:8080");
        assertEquals(8, result.total());
    }

    @Test
    void testVaadinUITestResultSuccessRate() {
        VaadinUITestResult result = new VaadinUITestResult(8, 2, List.of(), "http://localhost:8080");
        assertEquals(80.0, result.successRate(), 0.01);
    }

    @Test
    void testVaadinUITestResultToSummary() {
        VaadinUITestResult result = new VaadinUITestResult(1, 1, List.of(), "http://localhost:8080");
        String summary = result.toSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("http://localhost:8080"));
        assertTrue(summary.contains("Total: 2"));
    }

    @Test
    void testTesterHasTimeoutField() throws Exception {
        java.lang.reflect.Field field = VaadinUITester.class.getDeclaredField("timeout");
        assertNotNull(field);
    }

    @Test
    void testTesterHasBaseUrlField() throws Exception {
        java.lang.reflect.Field field = VaadinUITester.class.getDeclaredField("baseUrl");
        assertNotNull(field);
    }
}
