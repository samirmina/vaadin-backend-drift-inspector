package com.backendmcp.analysis.caching;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes caching configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing {@code @EnableCaching} on configuration classes</li>
 *   <li>Methods with {@code @Cacheable} but no cache names</li>
 *   <li>Cache eviction without corresponding cacheable population</li>
 *   <li>Missing TTL/expiration configuration</li>
 *   <li>Methods with side effects annotated {@code @Cacheable}</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class CachingAnalyzer {

    private static final Pattern ENABLE_CACHING_PATTERN =
        Pattern.compile("@EnableCaching");
    private static final Pattern CACHEABLE_PATTERN =
        Pattern.compile("@Cacheable");
    private static final Pattern CACHE_EVICT_PATTERN =
        Pattern.compile("@CacheEvict");
    private static final Pattern CACHE_PUT_PATTERN =
        Pattern.compile("@CachePut");
    private static final Pattern CACHE_CONFIG_PATTERN =
        Pattern.compile("spring\\.cache");
    private static final Pattern CACHEABLE_WITH_NAMES_PATTERN =
        Pattern.compile("@Cacheable\\([^)]*value\\s*=");
    private static final Pattern METHOD_WITH_SIDE_EFFECTS_PATTERN =
        Pattern.compile("(save|delete|remove|update|create|insert|post|put)");

        public CachingAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public CachingAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<CachingFinding> findings = new ArrayList<>();
        List<String> configClasses = new ArrayList<>();
        List<String> cachingEnabledClasses = new ArrayList<>();
        List<String> cacheableMethods = new ArrayList<>();
        List<String> cacheEvictMethods = new ArrayList<>();
        List<String> cachePutMethods = new ArrayList<>();
        AtomicBoolean hasEnableCaching = new AtomicBoolean(false);
        AtomicBoolean hasCacheConfig = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> {
                    String name = p.toString();
                    return name.endsWith(".java") || name.endsWith(".properties")
                        || name.endsWith(".yml") || name.endsWith(".yaml");
                })
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect @EnableCaching
                        if (ENABLE_CACHING_PATTERN.matcher(content).find()) {
                            cachingEnabledClasses.add(filePath);
                            hasEnableCaching.set(true);
                        }

                        // Detect @Configuration classes without @EnableCaching
                        if (content.contains("@Configuration") &&
                            !ENABLE_CACHING_PATTERN.matcher(content).find()) {
                            configClasses.add(filePath);
                        }

                        // Detect @Cacheable methods
                        if (CACHEABLE_PATTERN.matcher(content).find()) {
                            cacheableMethods.add(filePath);
                            if (!CACHEABLE_WITH_NAMES_PATTERN.matcher(content).find()) {
                                findings.add(new CachingFinding(
                                    "CACHEABLE_WITHOUT_NAMES",
                                    "Medium",
                                    filePath,
                                    "@Cacheable method without explicit cache names",
                                    "Specify cache names in @Cacheable(value = \"...\")"
                                ));
                            }
                        }

                        // Detect @CacheEvict methods
                        if (CACHE_EVICT_PATTERN.matcher(content).find()) {
                            cacheEvictMethods.add(filePath);
                        }

                        // Detect @CachePut methods
                        if (CACHE_PUT_PATTERN.matcher(content).find()) {
                            cachePutMethods.add(filePath);
                        }

                        // Detect @Cacheable on methods with side effects
                        if (CACHEABLE_PATTERN.matcher(content).find()) {
                            for (String line : lines) {
                                if (line.contains("@Cacheable") &&
                                    METHOD_WITH_SIDE_EFFECTS_PATTERN.matcher(line).find()) {
                                    findings.add(new CachingFinding(
                                        "CACHEABLE_WITH_SIDE_EFFECTS",
                                        "High",
                                        filePath,
                                        "@Cacheable on method with side-effect name (" +
                                            extractMethodName(line) + ")",
                                        "Use @CachePut for write operations; @Cacheable is for reads only"
                                    ));
                                    break;
                                }
                            }
                        }

                        // Detect cache config in application properties
                        String fileName = file.getFileName().toString();
                        if ((fileName.equals("application.properties") ||
                            fileName.equals("application.yml") ||
                            fileName.equals("application.yaml")) &&
                            CACHE_CONFIG_PATTERN.matcher(content).find()) {
                            hasCacheConfig.set(true);
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing @EnableCaching when cache annotations exist
        if ((!cacheableMethods.isEmpty() || !cacheEvictMethods.isEmpty() ||
             !cachePutMethods.isEmpty()) && !hasEnableCaching.get()) {
            findings.add(new CachingFinding(
                "MISSING_ENABLE_CACHING",
                "High",
                backendRoot.toString(),
                "Cache annotations used but @EnableCaching is missing",
                "Add @EnableCaching to a @Configuration class"
            ));
        }

        // Check for cache evict without corresponding cacheable
        if (!cacheEvictMethods.isEmpty() && cacheableMethods.isEmpty()) {
            findings.add(new CachingFinding(
                "CACHE_EVICT_WITHOUT_CACHEABLE",
                "Medium",
                backendRoot.toString(),
                "@CacheEvict used but no @Cacheable methods found",
                "Ensure cached data is populated before eviction"
            ));
        }

        // Check for missing cache TTL configuration
        if (hasCacheConfig.get() && !hasCacheTTLConfig(backendRoot)) {
            findings.add(new CachingFinding(
                "MISSING_CACHE_TTL",
                "Low",
                backendRoot.toString(),
                "No cache TTL/expiration configuration found",
                "Configure spring.cache.cache-names and TTL properties"
            ));
        }

                List<CachingFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new CachingAnalysisResult(
            filteredFindings,
            configClasses.size(),
            cachingEnabledClasses.size(),
            cacheableMethods.size(),
            cacheEvictMethods.size(),
            cachePutMethods.size(),
            hasEnableCaching.get(),
            hasCacheConfig.get()
        );
    }

    private static String extractMethodName(String line) {
        Matcher m = Pattern.compile("\\w+\\s+(\\w+)\\s*\\(").matcher(line);
        if (m.find()) {
            return m.group(1);
        }
        return "unknown";
    }

    private static boolean hasCacheTTLConfig(Path backendRoot) {
        try {
            return Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> {
                    String name = p.getFileName().toString();
                    return name.equals("application.properties") ||
                        name.equals("application.yml") ||
                        name.equals("application.yaml");
                })
                .anyMatch(file -> {
                    try {
                        String content = Files.readString(file);
                        return content.contains("ttl") ||
                            content.contains("expiration") ||
                            content.contains("expire") ||
                            content.contains("cache-ttl");
                    } catch (IOException e) {
                        return false;
                    }
                });
        } catch (IOException e) {
            return false;
        }
    }

    public static class CachingFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public CachingFinding(String ruleId, String severity, String filePath,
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

    public static class CachingAnalysisResult {
        private final List<CachingFinding> findings;
        private final int configClassCount;
        private final int cachingEnabledClassCount;
        private final int cacheableMethodCount;
        private final int cacheEvictMethodCount;
        private final int cachePutMethodCount;
        private final boolean hasEnableCaching;
        private final boolean hasCacheConfig;
        private final String schemaVersion;

                public CachingAnalysisResult(List<CachingFinding> findings,
                                     int configClassCount,
                                     int cachingEnabledClassCount,
                                     int cacheableMethodCount,
                                     int cacheEvictMethodCount,
                                     int cachePutMethodCount,
                                     boolean hasEnableCaching,
                                     boolean hasCacheConfig) {
            this(findings, configClassCount, cachingEnabledClassCount, cacheableMethodCount, cacheEvictMethodCount, cachePutMethodCount, hasEnableCaching, hasCacheConfig, "2.0");
        }

        public CachingAnalysisResult(List<CachingFinding> findings,
                                     int configClassCount,
                                     int cachingEnabledClassCount,
                                     int cacheableMethodCount,
                                     int cacheEvictMethodCount,
                                     int cachePutMethodCount,
                                     boolean hasEnableCaching,
                                     boolean hasCacheConfig, String schemaVersion) {
            this.findings = findings;
            this.configClassCount = configClassCount;
            this.cachingEnabledClassCount = cachingEnabledClassCount;
            this.cacheableMethodCount = cacheableMethodCount;
            this.cacheEvictMethodCount = cacheEvictMethodCount;
            this.cachePutMethodCount = cachePutMethodCount;
            this.hasEnableCaching = hasEnableCaching;
            this.hasCacheConfig = hasCacheConfig;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<CachingFinding> findings() { return findings; }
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
        public int configClassCount() { return configClassCount; }
        public int cachingEnabledClassCount() { return cachingEnabledClassCount; }
        public int cacheableMethodCount() { return cacheableMethodCount; }
        public int cacheEvictMethodCount() { return cacheEvictMethodCount; }
        public int cachePutMethodCount() { return cachePutMethodCount; }
        public boolean hasEnableCaching() { return hasEnableCaching; }
        public boolean hasCacheConfig() { return hasCacheConfig; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Caching Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Config classes: ").append(configClassCount).append("\n");
            sb.append("Classes with @EnableCaching: ").append(cachingEnabledClassCount).append("\n");
            sb.append("@Cacheable methods: ").append(cacheableMethodCount).append("\n");
            sb.append("@CacheEvict methods: ").append(cacheEvictMethodCount).append("\n");
            sb.append("@CachePut methods: ").append(cachePutMethodCount).append("\n");
            sb.append("Has @EnableCaching: ").append(hasEnableCaching).append("\n");
            sb.append("Has cache config: ").append(hasCacheConfig).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (CachingFinding f : findings) {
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
