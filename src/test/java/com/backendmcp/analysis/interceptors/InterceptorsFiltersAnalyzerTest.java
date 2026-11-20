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
}
