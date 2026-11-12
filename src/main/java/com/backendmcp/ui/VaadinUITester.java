package com.backendmcp.ui;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.WaitForSelectorState;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runs smoke tests against a running Vaadin application using Playwright.
 * Tests navigation, view rendering, component interaction, and accessibility.
 */
public class VaadinUITester {

    private final String baseUrl;
    private final Duration timeout;
    private final boolean headless;
    private final List<String> browserArgs;
    private final Map<String, Object> testResults;

    public VaadinUITester(String baseUrl) {
        this(baseUrl, Duration.ofSeconds(30), true, List.of(), new ConcurrentHashMap<>());
    }

    public VaadinUITester(String baseUrl, Duration timeout, boolean headless, 
                          List<String> browserArgs, Map<String, Object> testResults) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.timeout = timeout;
        this.headless = headless;
        this.browserArgs = browserArgs != null ? new ArrayList<>(browserArgs) : new ArrayList<>();
        this.testResults = testResults != null ? testResults : new ConcurrentHashMap<>();
    }

    public VaadinUITestResult runSmokeTests() {
        List<UITestCase> testCases = new ArrayList<>();
        testCases.add(new UITestCase("home-page-load", "Home page loads", this::testHomePageLoad));
        testCases.add(new UITestCase("navigation-menu", "Navigation menu works", this::testNavigationMenu));
        testCases.add(new UITestCase("view-routing", "View routing works", this::testViewRouting));
        testCases.add(new UITestCase("form-submission", "Form submission works", this::testFormSubmission));
        testCases.add(new UITestCase("grid-rendering", "Grid renders data", this::testGridRendering));
        testCases.add(new UITestCase("accessibility", "Basic accessibility", this::testAccessibility));
        testCases.add(new UITestCase("responsive-layout", "Responsive layout", this::testResponsiveLayout));

        try (Playwright playwright = Playwright.create()) {
            Browser browser = launchBrowser(playwright);
            BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(1280, 720)
                .setIgnoreHTTPSErrors(true));
            
            Page page = context.newPage();
            page.setDefaultTimeout(timeout.toMillis());

            List<UITestResult> results = new ArrayList<>();
            int passed = 0;
            int failed = 0;

            for (UITestCase testCase : testCases) {
                UITestResult result = runTestCase(page, testCase);
                results.add(result);
                if (result.success()) {
                    passed++;
                } else {
                    failed++;
                }
            }

            browser.close();

            return new VaadinUITestResult(passed, failed, results, baseUrl);
        } catch (Exception e) {
            return new VaadinUITestResult(0, testCases.size(), List.of(), baseUrl, e.getMessage());
        }
    }

    public VaadinUITestResult runCustomTests(List<UITestCase> customTests) {
        try (Playwright playwright = Playwright.create()) {
            Browser browser = launchBrowser(playwright);
            BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(1280, 720)
                .setIgnoreHTTPSErrors(true));
            
            Page page = context.newPage();
            page.setDefaultTimeout(timeout.toMillis());

            List<UITestResult> results = new ArrayList<>();
            int passed = 0;
            int failed = 0;

            for (UITestCase testCase : customTests) {
                UITestResult result = runTestCase(page, testCase);
                results.add(result);
                if (result.success()) {
                    passed++;
                } else {
                    failed++;
                }
            }

            browser.close();

            return new VaadinUITestResult(passed, failed, results, baseUrl);
        } catch (Exception e) {
            return new VaadinUITestResult(0, customTests.size(), List.of(), baseUrl, e.getMessage());
        }
    }

    private Browser launchBrowser(Playwright playwright) {
        List<String> args = new ArrayList<>(browserArgs);
        if (headless) {
            args.add("--headless=new");
        }
        args.add("--disable-gpu");
        args.add("--no-sandbox");
        args.add("--disable-dev-shm-usage");

        return playwright.chromium().launch(new BrowserType.LaunchOptions()
            .setHeadless(headless)
            .setArgs(args));
    }

    private UITestResult runTestCase(Page page, UITestCase testCase) {
        long start = System.currentTimeMillis();
        try {
            testCase.action().accept(page);
            return new UITestResult(testCase.name(), testCase.description(), true, 
                System.currentTimeMillis() - start, null);
        } catch (Exception e) {
            return new UITestResult(testCase.name(), testCase.description(), false, 
                System.currentTimeMillis() - start, e.getMessage());
        }
    }

    // Built-in test cases
    private void testHomePageLoad(Page page) {
        page.navigate(baseUrl);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        // Check for Vaadin loading indicator disappearance
        page.waitForSelector(".v-loading-indicator", new Page.WaitForSelectorOptions()
            .setState(WaitForSelectorState.HIDDEN)
            .setTimeout(5000));
        // Verify page has content
        String title = page.title();
        if (title == null || title.isEmpty()) {
            throw new RuntimeException("Page title is empty");
        }
    }

    private void testNavigationMenu(Page page) {
        page.navigate(baseUrl);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        
        // Look for common Vaadin navigation elements
        boolean foundNav = page.locator("vaadin-drawer-toggle, vaadin-tabs, nav, .navigation, [role=navigation]")
            .count() > 0;
        if (!foundNav) {
            // Try to find any clickable navigation
            foundNav = page.locator("a[href], button[role=menuitem]").count() > 0;
        }
        if (!foundNav) {
            throw new RuntimeException("No navigation elements found");
        }
    }

    private void testViewRouting(Page page) {
        page.navigate(baseUrl);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        
        // Try to find and click a navigation link
        Locator links = page.locator("a[href^='/'], a[router-link], vaadin-router-link");
        int count = (int) links.count();
        if (count > 0) {
            String href = links.first().getAttribute("href");
            if (href != null && !href.equals(baseUrl)) {
                page.navigate(href);
                page.waitForLoadState(LoadState.NETWORKIDLE);
            }
        }
    }

    private void testFormSubmission(Page page) {
        page.navigate(baseUrl);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        
        // Look for forms with vaadin-text-field, vaadin-button
        Locator form = page.locator("form, vaadin-form-layout").first();
        if (form.count() > 0) {
            Locator textField = form.locator("vaadin-text-field input, input[type=text], input[type=email]").first();
            Locator submitBtn = form.locator("vaadin-button, button[type=submit]").first();
            
            if (textField.count() > 0 && submitBtn.count() > 0) {
                textField.fill("test input");
                submitBtn.click();
                page.waitForLoadState(LoadState.NETWORKIDLE);
            }
        }
    }

    private void testGridRendering(Page page) {
        page.navigate(baseUrl);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        
        // Look for vaadin-grid
        Locator grid = page.locator("vaadin-grid").first();
        if (grid.count() > 0) {
            // Wait for grid to render rows
            page.waitForSelector("vaadin-grid [part~='row']", new Page.WaitForSelectorOptions().setTimeout(5000));
            int rowCount = (int) page.locator("vaadin-grid [part~='row']").count();
            if (rowCount == 0) {
                throw new RuntimeException("Grid has no rows");
            }
        }
    }

    private void testAccessibility(Page page) {
        page.navigate(baseUrl);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        
        // Basic accessibility checks
        String title = page.title();
        if (title == null || title.isEmpty()) {
            throw new RuntimeException("Missing page title");
        }
        
        // Check for heading structure
        Locator h1 = page.locator("h1").first();
        if (h1.count() == 0) {
            // Not a hard failure, just warning
        }
        
        // Check for landmark regions
        Locator main = page.locator("main, [role=main]").first();
        if (main.count() == 0) {
            // Not a hard failure
        }
    }

    private void testResponsiveLayout(Page page) {
        page.navigate(baseUrl);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        
        // Test mobile viewport
        page.setViewportSize(375, 667);
        page.waitForTimeout(500);
        
        // Check if content is still accessible (no horizontal scroll)
        Object scrollWidthObj = page.evaluate("document.documentElement.scrollWidth");
        Object clientWidthObj = page.evaluate("document.documentElement.clientWidth");
        double scrollWidth = scrollWidthObj instanceof Number ? ((Number) scrollWidthObj).doubleValue() : 0;
        double clientWidth = clientWidthObj instanceof Number ? ((Number) clientWidthObj).doubleValue() : 0;
        if (scrollWidth > clientWidth + 10) {
            throw new RuntimeException("Horizontal overflow detected on mobile viewport");
        }
        
        // Restore desktop viewport
        page.setViewportSize(1280, 720);
    }

    public static class Builder {
        private String baseUrl;
        private Duration timeout = Duration.ofSeconds(30);
        private boolean headless = true;
        private List<String> browserArgs = new ArrayList<>();
        private Map<String, Object> testResults = new ConcurrentHashMap<>();

        public Builder baseUrl(String url) {
            this.baseUrl = url;
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }

        public Builder headless(boolean headless) {
            this.headless = headless;
            return this;
        }

        public Builder browserArgs(List<String> args) {
            this.browserArgs = new ArrayList<>(args);
            return this;
        }

        public VaadinUITester build() {
            if (baseUrl == null || baseUrl.isEmpty()) {
                throw new IllegalStateException("baseUrl is required");
            }
            return new VaadinUITester(baseUrl, timeout, headless, browserArgs, testResults);
        }
    }
}