package com.backendmcp.spring;

import com.backendmcp.incremental.AnalysisCache;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.dataformat.yaml.YAMLGenerator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Validates Spring Boot application.yml/application.properties against
 * Spring Boot configuration metadata.
 */
public class SpringConfigValidator {

    private static final Logger log = LoggerFactory.getLogger(SpringConfigValidator.class);

    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory()
        .disable(YAMLGenerator.Feature.WRITE_DOC_START_MARKER));
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();
    private final AnalysisCache cache;

    public SpringConfigValidator() {
        this.cache = AnalysisCache.createDefault(Paths.get("."));
    }

    public SpringConfigValidator(AnalysisCache cache) {
        this.cache = cache;
    }

    public ConfigValidationResult validate(Path projectRoot, String profile) {
        return validate(projectRoot, profile, null);
    }

    public ConfigValidationResult validate(Path projectRoot, String profile, AnalysisCache externalCache) {
        AnalysisCache activeCache = externalCache != null ? externalCache : this.cache;
        
        // Compute cache key based on config files
        Map<String, String> fileHashes = new LinkedHashMap<>();
        List<String> candidates = new ArrayList<>();
        if (profile != null && !profile.isEmpty()) {
            candidates.add("application-" + profile + ".yml");
            candidates.add("application-" + profile + ".yaml");
            candidates.add("application-" + profile + ".properties");
        }
        candidates.add("application.yml");
        candidates.add("application.yaml");
        candidates.add("application.properties");
        
        for (String candidate : candidates) {
            Path path = projectRoot.resolve("src/main/resources").resolve(candidate);
            if (Files.exists(path)) {
                fileHashes.put(candidate, AnalysisCache.computeFileHash(path));
            }
        }
        candidates.add("pom.xml");
        Path pomPath = projectRoot.resolve("pom.xml");
        if (Files.exists(pomPath)) {
            fileHashes.put("pom.xml", AnalysisCache.computeFileHash(pomPath));
        }
        
        String cacheKey = AnalysisCache.createCacheKey("spring-config-validator", projectRoot, fileHashes);
        String cacheKeyWithProfile = cacheKey + "|profile=" + (profile != null ? profile : "");
        
        AnalysisCache activeCacheRef = externalCache != null ? externalCache : this.cache;
        ConfigValidationResult cached = activeCacheRef.get(cacheKeyWithProfile, fileHashes, ConfigValidationResult.class);
        if (cached != null) {
            log.debug("[SpringConfigValidator] Cache hit for {}", projectRoot);
            return cached;
        }

        log.debug("[SpringConfigValidator] Cache miss for {}, validating...", projectRoot);
        Path configFile = findConfigFile(projectRoot, profile);
        if (configFile == null) {
            ConfigValidationResult result = new ConfigValidationResult(false, 
                List.of("No application.yml or application.properties found"),
                List.of(), List.of(), List.of());
            cache.put(cacheKeyWithProfile, fileHashes, result);
            return result;
        }

        try {
            JsonNode config = YAML_MAPPER.readTree(Files.newInputStream(configFile));
            JsonNode metadata = loadConfigurationMetadata(projectRoot);
            
            ConfigValidationResult result = validateConfig(config, metadata, configFile.toString());
            cache.put(cacheKeyWithProfile, fileHashes, result);
            return result;
        } catch (IOException e) {
            ConfigValidationResult result = new ConfigValidationResult(false,
                List.of("Failed to parse config: " + e.getMessage()),
                List.of(), List.of(), List.of());
            cache.put(cacheKeyWithProfile, fileHashes, result);
            return result;
        }
    }

    private Path findConfigFile(Path projectRoot, String profile) {
        List<String> candidates = new ArrayList<>();
        
        if (profile != null && !profile.isEmpty()) {
            candidates.add("application-" + profile + ".yml");
            candidates.add("application-" + profile + ".yaml");
            candidates.add("application-" + profile + ".properties");
        }
        candidates.add("application.yml");
        candidates.add("application.yaml");
        candidates.add("application.properties");

        for (String candidate : candidates) {
            Path path = projectRoot.resolve("src/main/resources").resolve(candidate);
            if (Files.exists(path)) return path;
            
            path = projectRoot.resolve(candidate);
            if (Files.exists(path)) return path;
        }
        return null;
    }

    private JsonNode loadConfigurationMetadata(Path projectRoot) throws IOException {
        // Try to load from target/classes/META-INF/spring-configuration-metadata.json
        Path metadataPath = projectRoot.resolve("target/classes/META-INF/spring-configuration-metadata.json");
        if (Files.exists(metadataPath)) {
            return JSON_MAPPER.readTree(Files.newInputStream(metadataPath));
        }
        
        // Try to load from spring-boot-configuration-processor generated metadata
        Path altPath = projectRoot.resolve("target/spring-configuration-metadata.json");
        if (Files.exists(altPath)) {
            return JSON_MAPPER.readTree(Files.newInputStream(altPath));
        }
        
        // Return empty metadata if not found
        return JSON_MAPPER.createObjectNode();
    }

    private ConfigValidationResult validateConfig(JsonNode config, JsonNode metadata, String configFile) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> unknownProperties = new ArrayList<>();
        List<String> missingRequired = new ArrayList<>();

        // Get known properties from metadata
        Set<String> knownProperties = new HashSet<>();
        Set<String> requiredProperties = new HashSet<>();
        
        if (metadata.has("properties")) {
            JsonNode properties = metadata.get("properties");
            properties.fieldNames().forEachRemaining(knownProperties::add);
        }
        
        if (metadata.has("required")) {
            JsonNode required = metadata.get("required");
            if (required.isArray()) {
                for (JsonNode req : required) {
                    requiredProperties.add(req.asText());
                }
            }
        }

        // Flatten config to dot notation
        Map<String, JsonNode> flatConfig = flattenJson(config, "");
        
        // Check each property
        for (Map.Entry<String, JsonNode> entry : flatConfig.entrySet()) {
            String key = entry.getKey();
            if (!knownProperties.contains(key)) {
                unknownProperties.add(key + " (in " + configFile + ")");
            }
        }

        // Check required properties
        for (String required : requiredProperties) {
            if (!flatConfig.containsKey(required)) {
                missingRequired.add(required + " (required by Spring metadata)");
            }
        }

        boolean valid = errors.isEmpty() && missingRequired.isEmpty();
        
        return new ConfigValidationResult(valid, errors, warnings, unknownProperties, missingRequired);
    }

    private Map<String, JsonNode> flattenJson(JsonNode node, String prefix) {
        Map<String, JsonNode> result = new LinkedHashMap<>();
        if (node.isObject()) {
            node.fields().forEachRemaining(entry -> {
                String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
                if (entry.getValue().isObject() && !entry.getValue().isEmpty()) {
                    result.putAll(flattenJson(entry.getValue(), key));
                } else {
                    result.put(key, entry.getValue());
                }
            });
        }
        return result;
    }

    public record ConfigValidationResult(
        boolean valid,
        List<String> errors,
        List<String> warnings,
        List<String> unknownProperties,
        List<String> missingRequired
    ) implements java.io.Serializable {
        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }
        public String toSummary() {
            return "ConfigValidationResult[schemaVersion=2.0, valid=" + valid + ", errors=" + (errors==null?0:errors.size()) + ", warnings=" + (warnings==null?0:warnings.size()) + "]";
        }
    }
}