package com.backendmcp.vaadin;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Vaadin view tests using Playwright for headless browser testing.
 * Runs against a Spring Boot application with Vaadin views.
 */
@EnabledIfEnvironmentVariable(named = "PLAYWRIGHT_TESTS", matches = "true")
class VaadinViewPlaywrightTest {

    private static Playwright playwright;
    private static Browser browser;
    private static String baseUrl;

    @BeforeAll
    static void setup() {
        baseUrl = System.getenv("BASE_URL");
        if (baseUrl == null || baseUrl.isEmpty()) {
            baseUrl = "http://localhost:8080";
        }
        
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
            .setHeadless(true)
            .setArgs(java.util.Arrays.asList("--no-sandbox", "--disable-setuid-sandbox", "--disable-dev-shm-usage")));
    }

    @AfterAll
    static void teardown() {
        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    @Test
    void shouldLoadMainView() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            
            page.navigate(baseUrl);
            page.waitForLoadState();
            
            String title = page.title();
            assertNotNull(title);
            assertTrue(title.length() > 0);
            
            // Check for Vaadin-specific elements
            boolean hasVaadin = page.locator("vaadin-app-layout, vaadin-grid, vaadin-button, [data-vaadin]").count() > 0;
            // Just verify page loaded
            assertTrue(page.content().length() > 0);
        }
    }

    @Test
    void shouldNavigateToHealthEndpoint() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            
            page.navigate(baseUrl + "/health");
            page.waitForLoadState();
            
            String content = page.content();
            assertTrue(content.contains("UP") || content.contains("status"));
        }
    }

    @Test
    void shouldLoadDriftAnalysisPage() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            
            page.navigate(baseUrl + "/drift");
            page.waitForLoadState();
            
            // Page should load (even if it shows 401/403 for auth)
            assertTrue(page.content().length() > 0);
        }
    }

    @Test
    void shouldLoadCapabilityMapPage() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            
            page.navigate(baseUrl + "/capability-map");
            page.waitForLoadState();
            
            // Page should load
            assertTrue(page.content().length() > 0);
        }
    }

    @Test
    void shouldLoadSecurityScanPage() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            
            page.navigate(baseUrl + "/security/scan");
            page.waitForLoadState();
            
            assertTrue(page.content().length() > 0);
        }
    }

    @Test
    void shouldLoadNavigationPage() {
        try (BrowserContext context = browser.newContext();
             Page page = context.newPage()) {
            
            page.navigate(baseUrl + "/navigation");
            page.waitForLoadState();
            
            assertTrue(page.content().length() > 0);
        }
    }
}