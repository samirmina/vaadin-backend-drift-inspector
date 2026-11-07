package com.backendmcp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

public class ConfigLoader {
    
    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());
    private static final String[] CONFIG_PATHS = {
        "drift-inspector.yaml",
        "drift-inspector.yml",
        ".drift-inspector.yaml",
        ".drift-inspector.yml",
        "config/drift-inspector.yaml",
        "config/drift-inspector.yml"
    };
    
    public static DriftInspectorConfig load(Path configFileOrDir) {
        Path workingDir;
        
        if (configFileOrDir == null) {
            workingDir = Paths.get("").toAbsolutePath();
        } else if (Files.isDirectory(configFileOrDir)) {
            workingDir = configFileOrDir.toAbsolutePath();
        } else {
            // It's a file, use its parent directory
            workingDir = configFileOrDir.getParent();
            if (workingDir == null) {
                workingDir = Paths.get("").toAbsolutePath();
            } else {
                workingDir = workingDir.toAbsolutePath();
            }
        }
        
        // Try to find config file
        Optional<Path> configPath = findConfigFile(workingDir);
        
        if (configPath.isPresent()) {
            try {
                return YAML_MAPPER.readValue(configPath.get().toFile(), DriftInspectorConfig.class);
            } catch (IOException e) {
                System.err.println("Warning: Failed to parse config file " + configPath.get() + ": " + e.getMessage());
            }
        }
        
        // Return defaults if no config found or parse failed
        return DriftInspectorConfig.defaults();
    }
    
    private static Optional<Path> findConfigFile(Path workingDir) {
        for (String configName : CONFIG_PATHS) {
            Path candidate = workingDir.resolve(configName);
            if (Files.exists(candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }
    
    public static void writeTemplate(Path outputPath) throws IOException {
        DriftInspectorConfig template = DriftInspectorConfig.defaults();
        YAML_MAPPER.writerWithDefaultPrettyPrinter().writeValue(outputPath.toFile(), template);
    }
}
