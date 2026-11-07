package com.backendmcp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class ConfigLoader {

    public static DriftInspectorConfig load(Path configFile) {
        if (configFile == null || !Files.exists(configFile)) {
            return DriftInspectorConfig.defaults();
        }
        
        try {
            ObjectMapper mapper = new ObjectMapper(new YAMLFactory());
            return mapper.readValue(Files.readAllBytes(configFile), DriftInspectorConfig.class);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load config from " + configFile, e);
        }
    }
}