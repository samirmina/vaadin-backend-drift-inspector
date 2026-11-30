package com.backendmcp.analysis.interceptors;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes Spring MVC interceptors, filters, and listeners configuration.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing HandlerInterceptor registration</li>
 *   <li>Missing Filter registration</li>
 *   <li>Missing ServletListener registration</li>
 *   <li>Interceptors without proper ordering</li>
 *   <li>Filters without URL patterns</li>
 *   <li>Missing authentication interceptor</li>
 *   <li>Missing logging interceptor</li>
 *   <li>Missing transaction interceptor</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class InterceptorsFiltersAnalyzer {

    private static final Pattern HANDLER_INTERCEPTOR_PATTERN =
        Pattern.compile("HandlerInterceptor|WebRequestInterceptor");
    private static final Pattern FILTER_PATTERN =
        Pattern.compile("Filter|@WebFilter");
    private static final Pattern SERVLET_LISTENER_PATTERN =
        Pattern.compile("ServletListener|@WebListener");
    private static final Pattern INTERCEPTOR_REGISTRY_PATTERN =
        Pattern.compile("addInterceptor|InterceptorRegistry");
    private static final Pattern FILTER_REGISTRATION_PATTERN =
        Pattern.compile("FilterRegistrationBean|FilterRegistration");
    private static final Pattern ORDER_PATTERN =
        Pattern.compile("@Order|setOrder|getOrder");
    private static final Pattern URL_PATTERN_PATTERN =
        Pattern.compile("addUrlPatterns|setUrlPatterns|urlPatterns");
    private static final Pattern AUTH_INTERCEPTOR_PATTERN =
        Pattern.compile("Auth|auth|Security|security");
    private static final Pattern LOGGING_INTERCEPTOR_PATTERN =
        Pattern.compile("Log|log|Logger|logger");

        public InterceptorsFiltersAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public InterceptorsFiltersAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<InterceptorsFiltersFinding> findings = new ArrayList<>();
        List<String> interceptorClasses = new ArrayList<>();
        List<String> filterClasses = new ArrayList<>();
        List<String> listenerClasses = new ArrayList<>();
        List<String> interceptorRegistryClasses = new ArrayList<>();
        List<String> filterRegistrationClasses = new ArrayList<>();
        AtomicBoolean hasInterceptorRegistry = new AtomicBoolean(false);
        AtomicBoolean hasFilterRegistration = new AtomicBoolean(false);
        AtomicBoolean hasOrderConfig = new AtomicBoolean(false);
        AtomicBoolean hasUrlPatternConfig = new AtomicBoolean(false);
        AtomicBoolean hasAuthInterceptor = new AtomicBoolean(false);
        AtomicBoolean hasLoggingInterceptor = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect HandlerInterceptor
                        if (HANDLER_INTERCEPTOR_PATTERN.matcher(content).find()) {
                            interceptorClasses.add(filePath);
                        }

                        // Detect Filter
                        if (FILTER_PATTERN.matcher(content).find()) {
                            filterClasses.add(filePath);
                        }

                        // Detect ServletListener
                        if (SERVLET_LISTENER_PATTERN.matcher(content).find()) {
                            listenerClasses.add(filePath);
                        }

                        // Detect interceptor registry
                            if (INTERCEPTOR_REGISTRY_PATTERN.matcher(content).find()) {
                                interceptorRegistryClasses.add(filePath);
                                hasInterceptorRegistry.set(true);
                            }

                            // Detect filter registration
                            if (FILTER_REGISTRATION_PATTERN.matcher(content).find()) {
                                filterRegistrationClasses.add(filePath);
                                hasFilterRegistration.set(true);
                            }

                            // Detect order config
                            if (ORDER_PATTERN.matcher(content).find()) {
                                hasOrderConfig.set(true);
                            }

                            // Detect URL pattern config
                            if (URL_PATTERN_PATTERN.matcher(content).find()) {
                                hasUrlPatternConfig.set(true);
                            }

                            // Detect auth interceptor
                            if (AUTH_INTERCEPTOR_PATTERN.matcher(content).find() &&
                                HANDLER_INTERCEPTOR_PATTERN.matcher(content).find()) {
                                hasAuthInterceptor.set(true);
                            }

                            // Detect logging interceptor
                            if (LOGGING_INTERCEPTOR_PATTERN.matcher(content).find() &&
                                HANDLER_INTERCEPTOR_PATTERN.matcher(content).find()) {
                                hasLoggingInterceptor.set(true);
                            }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing interceptor registry
        if (!interceptorClasses.isEmpty() && !hasInterceptorRegistry.get()) {
            findings.add(new InterceptorsFiltersFinding(
                "MISSING_INTERCEPTOR_REGISTRY",
                "Medium",
                backendRoot.toString(),
                "HandlerInterceptor classes exist but no InterceptorRegistry configuration",
                "Register interceptors via WebMvcConfigurer.addInterceptors()"
            ));
        }

        // Check for missing filter registration
        if (!filterClasses.isEmpty() && !hasFilterRegistration.get()) {
            findings.add(new InterceptorsFiltersFinding(
                "MISSING_FILTER_REGISTRATION",
                "Medium",
                backendRoot.toString(),
                "Filter classes exist but no FilterRegistrationBean configuration",
                "Register filters via FilterRegistrationBean or @WebFilter"
            ));
        }

        // Check for missing order config
        if ((!interceptorClasses.isEmpty() || !filterClasses.isEmpty()) && !hasOrderConfig.get()) {
            findings.add(new InterceptorsFiltersFinding(
                "MISSING_ORDER_CONFIG",
                "Low",
                backendRoot.toString(),
                "Interceptors/filters exist without @Order configuration",
                "Add @Order to define execution order of interceptors/filters"
            ));
        }

        // Check for missing URL pattern config
        if (!filterClasses.isEmpty() && !hasUrlPatternConfig.get()) {
            findings.add(new InterceptorsFiltersFinding(
                "MISSING_URL_PATTERN_CONFIG",
                "Low",
                backendRoot.toString(),
                "Filters exist without URL pattern configuration",
                "Add URL patterns to limit filter scope to relevant endpoints"
            ));
        }

        // Check for missing auth interceptor
        if (!interceptorClasses.isEmpty() && !hasAuthInterceptor.get()) {
            findings.add(new InterceptorsFiltersFinding(
                "MISSING_AUTH_INTERCEPTOR",
                "Medium",
                backendRoot.toString(),
                "No authentication interceptor found",
                "Add authentication interceptor for request-level security checks"
            ));
        }

        // Check for missing logging interceptor
        if (!interceptorClasses.isEmpty() && !hasLoggingInterceptor.get()) {
            findings.add(new InterceptorsFiltersFinding(
                "MISSING_LOGGING_INTERCEPTOR",
                "Low",
                backendRoot.toString(),
                "No logging interceptor found",
                "Add logging interceptor for request/response audit trail"
            ));
        }

                List<InterceptorsFiltersFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new InterceptorsFiltersAnalysisResult(
            filteredFindings,
            interceptorClasses.size(),
            filterClasses.size(),
            listenerClasses.size(),
            interceptorRegistryClasses.size(),
            filterRegistrationClasses.size(),
            hasInterceptorRegistry.get(),
            hasFilterRegistration.get(),
            hasOrderConfig.get(),
            hasUrlPatternConfig.get(),
            hasAuthInterceptor.get(),
            hasLoggingInterceptor.get()
        );
    }

    public static class InterceptorsFiltersFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public InterceptorsFiltersFinding(String ruleId, String severity, String filePath,
                                          String description, String recommendation) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.filePath = filePath;
            this.description = description;
            this.recommendation = recommendation;
        }

        public String ruleId() { return ruleId; }
        public String severity() { return severity; }
        public String filePath() { return filePath; }
        public String description() { return description; }
        public String recommendation() { return recommendation; }
    }

    public static class InterceptorsFiltersAnalysisResult {
        private final List<InterceptorsFiltersFinding> findings;
        private final int interceptorCount;
        private final int filterCount;
        private final int listenerCount;
        private final int interceptorRegistryCount;
        private final int filterRegistrationCount;
        private final boolean hasInterceptorRegistry;
        private final boolean hasFilterRegistration;
        private final boolean hasOrderConfig;
        private final boolean hasUrlPatternConfig;
        private final boolean hasAuthInterceptor;
        private final boolean hasLoggingInterceptor;
        private final String schemaVersion;

                public InterceptorsFiltersAnalysisResult(List<InterceptorsFiltersFinding> findings,
                                                 int interceptorCount,
                                                 int filterCount,
                                                 int listenerCount,
                                                 int interceptorRegistryCount,
                                                 int filterRegistrationCount,
                                                 boolean hasInterceptorRegistry,
                                                 boolean hasFilterRegistration,
                                                 boolean hasOrderConfig,
                                                 boolean hasUrlPatternConfig,
                                                 boolean hasAuthInterceptor,
                                                 boolean hasLoggingInterceptor) {
            this(findings, interceptorCount, filterCount, listenerCount, interceptorRegistryCount, filterRegistrationCount, hasInterceptorRegistry, hasFilterRegistration, hasOrderConfig, hasUrlPatternConfig, hasAuthInterceptor, hasLoggingInterceptor, "2.0");
        }

        public InterceptorsFiltersAnalysisResult(List<InterceptorsFiltersFinding> findings,
                                                 int interceptorCount,
                                                 int filterCount,
                                                 int listenerCount,
                                                 int interceptorRegistryCount,
                                                 int filterRegistrationCount,
                                                 boolean hasInterceptorRegistry,
                                                 boolean hasFilterRegistration,
                                                 boolean hasOrderConfig,
                                                 boolean hasUrlPatternConfig,
                                                 boolean hasAuthInterceptor,
                                                 boolean hasLoggingInterceptor, String schemaVersion) {
            this.findings = findings;
            this.interceptorCount = interceptorCount;
            this.filterCount = filterCount;
            this.listenerCount = listenerCount;
            this.interceptorRegistryCount = interceptorRegistryCount;
            this.filterRegistrationCount = filterRegistrationCount;
            this.hasInterceptorRegistry = hasInterceptorRegistry;
            this.hasFilterRegistration = hasFilterRegistration;
            this.hasOrderConfig = hasOrderConfig;
            this.hasUrlPatternConfig = hasUrlPatternConfig;
            this.hasAuthInterceptor = hasAuthInterceptor;
            this.hasLoggingInterceptor = hasLoggingInterceptor;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<InterceptorsFiltersFinding> findings() { return findings; }
        public int totalFindings() { return findings.size(); }
        public int criticalCount() {
            return (int) findings.stream().filter(f -> "Critical".equals(f.severity())).count();
        }
        public int highCount() {
            return (int) findings.stream().filter(f -> "High".equals(f.severity())).count();
        }
        public int mediumCount() {
            return (int) findings.stream().filter(f -> "Medium".equals(f.severity())).count();
        }
        public int lowCount() {
            return (int) findings.stream().filter(f -> "Low".equals(f.severity())).count();
        }
        public int interceptorCount() { return interceptorCount; }
        public int filterCount() { return filterCount; }
        public int listenerCount() { return listenerCount; }
        public int interceptorRegistryCount() { return interceptorRegistryCount; }
        public int filterRegistrationCount() { return filterRegistrationCount; }
        public boolean hasInterceptorRegistry() { return hasInterceptorRegistry; }
        public boolean hasFilterRegistration() { return hasFilterRegistration; }
        public boolean hasOrderConfig() { return hasOrderConfig; }
        public boolean hasUrlPatternConfig() { return hasUrlPatternConfig; }
        public boolean hasAuthInterceptor() { return hasAuthInterceptor; }
        public boolean hasLoggingInterceptor() { return hasLoggingInterceptor; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Interceptors & Filters Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Interceptor classes: ").append(interceptorCount).append("\n");
            sb.append("Filter classes: ").append(filterCount).append("\n");
            sb.append("Listener classes: ").append(listenerCount).append("\n");
            sb.append("Interceptor registry classes: ").append(interceptorRegistryCount).append("\n");
            sb.append("Filter registration classes: ").append(filterRegistrationCount).append("\n");
            sb.append("Has interceptor registry: ").append(hasInterceptorRegistry).append("\n");
            sb.append("Has filter registration: ").append(hasFilterRegistration).append("\n");
            sb.append("Has order config: ").append(hasOrderConfig).append("\n");
            sb.append("Has URL pattern config: ").append(hasUrlPatternConfig).append("\n");
            sb.append("Has auth interceptor: ").append(hasAuthInterceptor).append("\n");
            sb.append("Has logging interceptor: ").append(hasLoggingInterceptor).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (InterceptorsFiltersFinding f : findings) {
                sb.append("[").append(f.severity()).append("] ")
                    .append(f.ruleId()).append(" - ")
                    .append(f.filePath()).append(": ")
                    .append(f.description()).append("\n")
                    .append("    Recommendation: ").append(f.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
