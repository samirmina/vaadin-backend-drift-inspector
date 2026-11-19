package com.example.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String name = "Default App";
    private int version = 1;
    private FeatureFlags features = new FeatureFlags();

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public FeatureFlags getFeatures() {
        return features;
    }

    public void setFeatures(FeatureFlags features) {
        this.features = features;
    }

    public static class FeatureFlags {
        private boolean enableNewApi = false;
        private boolean enableMetrics = true;

        public boolean isEnableNewApi() {
            return enableNewApi;
        }

        public void setEnableNewApi(boolean enableNewApi) {
            this.enableNewApi = enableNewApi;
        }

        public boolean isEnableMetrics() {
            return enableMetrics;
        }

        public void setEnableMetrics(boolean enableMetrics) {
            this.enableMetrics = enableMetrics;
        }
    }
}