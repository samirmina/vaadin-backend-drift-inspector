package com.backendmcp.ui;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.*;

class VaadinUITesterMutationTest {

    @Test
    void builderRejectsMissingBaseUrl() {
        assertThatThrownBy(() -> new VaadinUITester.Builder().build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("baseUrl");
    }

    @Test
    void builderRejectsEmptyBaseUrl() {
        assertThatThrownBy(() -> new VaadinUITester.Builder().baseUrl("").build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("baseUrl");
    }

    @Test
    void builderAppliesAllOptions() {
        VaadinUITester tester = new VaadinUITester.Builder()
                .baseUrl("http://localhost:8080/")
                .timeout(Duration.ofSeconds(5))
                .headless(false)
                .browserArgs(List.of("--foo"))
                .build();
        assertThat(tester).isNotNull();
    }

    @Test
    void constructorStripsTrailingSlash() throws Exception {
        VaadinUITester tester = new VaadinUITester("http://localhost:8080/");
        var f = VaadinUITester.class.getDeclaredField("baseUrl");
        f.setAccessible(true);
        assertThat(f.get(tester)).isEqualTo("http://localhost:8080");
    }

    @Test
    void constructorKeepsNonTrailingSlash() throws Exception {
        VaadinUITester tester = new VaadinUITester("http://localhost:8080/app");
        var f = VaadinUITester.class.getDeclaredField("baseUrl");
        f.setAccessible(true);
        assertThat(f.get(tester)).isEqualTo("http://localhost:8080/app");
    }

    @Test
    void constructorDefaults() throws Exception {
        VaadinUITester tester = new VaadinUITester("http://localhost:8080");
        var timeout = VaadinUITester.class.getDeclaredField("timeout");
        timeout.setAccessible(true);
        assertThat(timeout.get(tester)).isEqualTo(Duration.ofSeconds(30));
        var headless = VaadinUITester.class.getDeclaredField("headless");
        headless.setAccessible(true);
        assertThat(headless.get(tester)).isEqualTo(Boolean.TRUE);
        var browserArgs = VaadinUITester.class.getDeclaredField("browserArgs");
        browserArgs.setAccessible(true);
        assertThat((List<?>) browserArgs.get(tester)).isEmpty();
    }

    @Test
    void constructorHandlesNullArgsAndResults() throws Exception {
        VaadinUITester tester = new VaadinUITester("http://localhost:8080", Duration.ofSeconds(1), true, null, null);
        var browserArgs = VaadinUITester.class.getDeclaredField("browserArgs");
        browserArgs.setAccessible(true);
        assertThat((List<?>) browserArgs.get(tester)).isEmpty();
        var testResults = VaadinUITester.class.getDeclaredField("testResults");
        testResults.setAccessible(true);
        assertThat((Map<?, ?>) testResults.get(tester)).isEmpty();
    }

    @Test
    void constructorCopiesBrowserArgs() throws Exception {
        java.util.ArrayList<String> args = new java.util.ArrayList<>(List.of("--a"));
        VaadinUITester tester = new VaadinUITester("http://localhost:8080", Duration.ofSeconds(1), true, args, Map.of());
        args.add("--b");
        var browserArgs = VaadinUITester.class.getDeclaredField("browserArgs");
        browserArgs.setAccessible(true);
        assertThat((List<String>) browserArgs.get(tester)).containsExactly("--a");
    }

    @Test
    void uiTestCaseFactory() {
        AtomicBoolean called = new AtomicBoolean(false);
        Consumer<com.microsoft.playwright.Page> action = p -> called.set(true);
        UITestCase tc = UITestCase.of("n", "d", action);
        assertThat(tc.name()).isEqualTo("n");
        assertThat(tc.description()).isEqualTo("d");
        assertThat(tc.action()).isSameAs(action);
    }

    @Test
    void uiTestResultFactories() {
        UITestResult pass = UITestResult.passed("a", "b", 10L);
        assertThat(pass.success()).isTrue();
        assertThat(pass.errorMessage()).isNull();
        assertThat(pass.durationMs()).isEqualTo(10L);
        UITestResult fail = UITestResult.failed("a", "b", 11L, "err");
        assertThat(fail.success()).isFalse();
        assertThat(fail.errorMessage()).isEqualTo("err");
        assertThat(fail.durationMs()).isEqualTo(11L);
    }

    @Test
    void vaadinResultTotalAndSuccessRate() {
        VaadinUITestResult r = new VaadinUITestResult(3, 1, List.of(), "http://x");
        assertThat(r.total()).isEqualTo(4);
        assertThat(r.successRate()).isEqualTo(75.0);
        assertThat(r.error()).isNull();
    }

    @Test
    void vaadinResultZeroTotalSuccessRate() {
        VaadinUITestResult r = new VaadinUITestResult(0, 0, List.of(), "http://x");
        assertThat(r.total()).isEqualTo(0);
        assertThat(r.successRate()).isEqualTo(0.0);
    }

    @Test
    void vaadinResultSummaryContainsDetails() {
        UITestResult ok = UITestResult.passed("ok", "desc", 5L);
        UITestResult bad = UITestResult.failed("bad", "desc", 7L, "boom");
        VaadinUITestResult r = new VaadinUITestResult(1, 1, List.of(ok, bad), "http://base", "fatal");
        String summary = r.toSummary();
        assertThat(summary).contains("http://base");
        assertThat(summary).contains("Total: 2");
        assertThat(summary).contains("Passed: 1");
        assertThat(summary).contains("Failed: 1");
        assertThat(summary).contains("50.0%");
        assertThat(summary).contains("✓ ok (5ms)");
        assertThat(summary).contains("✗ bad (7ms) - boom");
        assertThat(summary).contains("Error: fatal");
    }

    @Test
    void vaadinResultSummaryNoError() {
        VaadinUITestResult r = new VaadinUITestResult(1, 0, List.of(UITestResult.passed("ok", "d", 1L)), "http://base");
        assertThat(r.toSummary()).doesNotContain("Error:");
    }
}
