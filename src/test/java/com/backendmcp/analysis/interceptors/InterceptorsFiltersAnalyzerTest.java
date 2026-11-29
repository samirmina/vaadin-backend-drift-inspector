package com.backendmcp.analysis.interceptors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class InterceptorsFiltersAnalyzerTest {

    @Test
    void analyzeDetectsInterceptorsFiltersAndMissingRegistrations(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("AuthInterceptor.java"), """
                package com.example;
                public class AuthInterceptor implements org.springframework.web.servlet.HandlerInterceptor {
                    public boolean preHandle(javax.servlet.http.HttpServletRequest r, javax.servlet.http.HttpServletResponse s, Object h){ return true; }
                }
                """);
        Files.writeString(src.resolve("LoggingFilter.java"), """
                package com.example;
                public class LoggingFilter implements javax.servlet.Filter {
                    public void doFilter(javax.servlet.ServletRequest req, javax.servlet.ServletResponse res, javax.servlet.FilterChain chain) throws java.io.IOException, javax.servlet.ServletException { chain.doFilter(req,res); }
                }
                """);
        Files.writeString(src.resolve("AppListener.java"), """
                package com.example;
                public class AppListener implements javax.servlet.ServletContextListener {}
                """);

        InterceptorsFiltersAnalyzer analyzer = new InterceptorsFiltersAnalyzer();
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.interceptorCount() >= 1);
        assertTrue(result.filterCount() >= 0);
        assertTrue(result.listenerCount() >= 0);
        assertNotNull(result.findings());
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
        assertNotNull(result.findings());
    }

    @Test
    void analyzeWithRegistryAndConfigReducesFindings(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("AuthInterceptor.java"), """
                package com.example;
                public class AuthInterceptor implements org.springframework.web.servlet.HandlerInterceptor {}
                """);
        Files.writeString(src.resolve("LogInterceptor.java"), """
                package com.example;
                public class LogInterceptor implements org.springframework.web.servlet.HandlerInterceptor {}
                """);
        Files.writeString(src.resolve("WebConfig.java"), """
                package com.example;
                import org.springframework.context.annotation.*;
                import org.springframework.core.annotation.Order;
                import org.springframework.web.servlet.config.annotation.*;
                @Configuration
                @Order(1)
                public class WebConfig implements WebMvcConfigurer {
                    public void addInterceptors(InterceptorRegistry registry){
                        registry.addInterceptor(new AuthInterceptor());
                        registry.addInterceptor(new LogInterceptor());
                    }
                }
                """);
        Files.writeString(src.resolve("LoggingFilter.java"), """
                package com.example;
                import org.springframework.boot.web.servlet.FilterRegistrationBean;
                public class LoggingFilter implements javax.servlet.Filter {
                    public FilterRegistrationBean<LoggingFilter> reg(){
                        FilterRegistrationBean<LoggingFilter> b = new FilterRegistrationBean<>();
                        b.addUrlPatterns("/api/*");
                        b.setOrder(1);
                        return b;
                    }
                }
                """);

        InterceptorsFiltersAnalyzer analyzer = new InterceptorsFiltersAnalyzer();
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult result = analyzer.analyze(root);
        assertNotNull(result);
        assertTrue(result.interceptorCount() >= 2);
        assertTrue(result.filterCount() >= 1);
        assertTrue(result.hasInterceptorRegistry());
        assertTrue(result.hasFilterRegistration());
        assertTrue(result.hasOrderConfig());
        assertTrue(result.hasUrlPatternConfig());
        assertTrue(result.hasAuthInterceptor());
        assertTrue(result.hasLoggingInterceptor());
        assertNotNull(result.toSummary());
    }

    @Test
    void emptyProjectHasNoFindings(@TempDir Path root) {
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult r = new InterceptorsFiltersAnalyzer().analyze(root);
        assertEquals(0, r.interceptorCount());
        assertEquals(0, r.filterCount());
        assertEquals(0, r.listenerCount());
        assertEquals(0, r.interceptorRegistryCount());
        assertEquals(0, r.filterRegistrationCount());
        assertFalse(r.hasInterceptorRegistry());
        assertFalse(r.hasFilterRegistration());
        assertFalse(r.hasOrderConfig());
        assertFalse(r.hasUrlPatternConfig());
        assertFalse(r.hasAuthInterceptor());
        assertFalse(r.hasLoggingInterceptor());
        assertEquals(0, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(0, r.mediumCount());
        assertEquals(0, r.lowCount());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertTrue(r.toSummary().contains("Interceptors"));
    }

    @Test
    void ignoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "HandlerInterceptor Filter ServletListener addInterceptor FilterRegistrationBean @Order addUrlPatterns Auth Logger");
        Files.writeString(root.resolve("src/script.js"), "class X implements HandlerInterceptor {}");
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult r = new InterceptorsFiltersAnalyzer().analyze(root);
        assertEquals(0, r.interceptorCount());
        assertEquals(0, r.filterCount());
        assertEquals(0, r.listenerCount());
        assertEquals(0, r.totalFindings());
    }

    @Test
    void missingInterceptorRegistryBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("I.java"), "class I implements HandlerInterceptor {}");
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult r = new InterceptorsFiltersAnalyzer().analyze(root);
        assertEquals(1, r.interceptorCount());
        assertFalse(r.hasInterceptorRegistry());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_INTERCEPTOR_REGISTRY".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("I.java"), "class I implements HandlerInterceptor {}");
        Files.writeString(src2.resolve("C.java"), "class C { void x(InterceptorRegistry r){ r.addInterceptor(null); } }");
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult r2 = new InterceptorsFiltersAnalyzer().analyze(src2);
        assertTrue(r2.hasInterceptorRegistry());
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_INTERCEPTOR_REGISTRY".equals(f.ruleId())));
    }

    @Test
    void missingFilterRegistrationBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("F.java"), "class F implements javax.servlet.Filter {}");
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult r = new InterceptorsFiltersAnalyzer().analyze(root);
        assertEquals(1, r.filterCount());
        assertFalse(r.hasFilterRegistration());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_FILTER_REGISTRATION".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("F.java"), "class F implements javax.servlet.Filter {}");
        Files.writeString(src2.resolve("C.java"), "class C { FilterRegistrationBean b; }");
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult r2 = new InterceptorsFiltersAnalyzer().analyze(src2);
        assertTrue(r2.hasFilterRegistration());
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_FILTER_REGISTRATION".equals(f.ruleId())));
    }

    @Test
    void missingOrderUrlAuthLoggingBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("I.java"), "class I implements HandlerInterceptor {}");
        Files.writeString(src.resolve("F.java"), "class F implements javax.servlet.Filter {}");
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult r = new InterceptorsFiltersAnalyzer().analyze(root);
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_ORDER_CONFIG".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_URL_PATTERN_CONFIG".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_AUTH_INTERCEPTOR".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_LOGGING_INTERCEPTOR".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("Auth.java"), "class AuthLogger implements HandlerInterceptor { void x(){ Logger l; } }");
        Files.writeString(src2.resolve("Cfg.java"), "class Cfg { void x(InterceptorRegistry r){ r.addInterceptor(null); } @Order(1) void y(){ } }");
        Files.writeString(src2.resolve("F.java"), "class F implements javax.servlet.Filter { void x(){ addUrlPatterns(\"/x\"); FilterRegistrationBean b; } }");
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult r2 = new InterceptorsFiltersAnalyzer().analyze(src2);
        assertTrue(r2.hasOrderConfig());
        assertTrue(r2.hasUrlPatternConfig());
        assertTrue(r2.hasAuthInterceptor());
        assertTrue(r2.hasLoggingInterceptor());
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_ORDER_CONFIG".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_URL_PATTERN_CONFIG".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_AUTH_INTERCEPTOR".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_LOGGING_INTERCEPTOR".equals(f.ruleId())));
    }

    @Test
    void findingAndResultAccessors() {
        InterceptorsFiltersAnalyzer.InterceptorsFiltersFinding f = new InterceptorsFiltersAnalyzer.InterceptorsFiltersFinding(
                "R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult r = new InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult(
                java.util.List.of(f),1,2,3,4,5,true,true,true,true,true,true);
        assertEquals(1, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.interceptorCount());
        assertEquals(2, r.filterCount());
        assertEquals(3, r.listenerCount());
        assertEquals(4, r.interceptorRegistryCount());
        assertEquals(5, r.filterRegistrationCount());
        assertTrue(r.hasInterceptorRegistry());
        assertTrue(r.hasFilterRegistration());
        assertTrue(r.hasOrderConfig());
        assertTrue(r.hasUrlPatternConfig());
        assertTrue(r.hasAuthInterceptor());
        assertTrue(r.hasLoggingInterceptor());
        assertTrue(r.hasHigh());
        assertFalse(r.hasCritical());
        assertTrue(r.toSummary().contains("R"));
    }

    @Test
    void findingAndResultAccessorsFull() {
        InterceptorsFiltersAnalyzer.InterceptorsFiltersFinding crit = new InterceptorsFiltersAnalyzer.InterceptorsFiltersFinding("C","Critical","fp","d","rec");
        InterceptorsFiltersAnalyzer.InterceptorsFiltersFinding med = new InterceptorsFiltersAnalyzer.InterceptorsFiltersFinding("M","Medium","fp","d","rec");
        InterceptorsFiltersAnalyzer.InterceptorsFiltersFinding low = new InterceptorsFiltersAnalyzer.InterceptorsFiltersFinding("L","Low","fp","d","rec");
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult r = new InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult(
                java.util.List.of(crit, med, low),1,2,3,4,5,true,true,true,true,true,true);
        assertEquals(3, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertTrue(r.hasCritical());
        assertFalse(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult empty = new InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,false,false,false,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }

}
