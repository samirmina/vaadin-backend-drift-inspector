package com.backendmcp.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class PlatformAnalysisResultTest {

    @TempDir
    Path tempDir;

    @Test
    void success_createsSuccessfulResult() {
        Map<String, Object> results = Map.of("key1", "value1", "key2", 42);
        Duration duration = Duration.ofSeconds(30);

        PlatformAnalysisResult result = PlatformAnalysisResult.success(results, duration);

        assertThat(result.success()).isTrue();
        assertThat(result.errorMessage()).isNull();
        assertThat(result.results()).isEqualTo(results);
        assertThat(result.duration()).isEqualTo(duration);
        assertThat(result.reportPath()).isEmpty();
    }

    @Test
    void failure_withResults_createsFailedResult() {
        Map<String, Object> results = Map.of("partial", "data");
        Duration duration = Duration.ofSeconds(5);

        PlatformAnalysisResult result = PlatformAnalysisResult.failure("Build failed", results, duration);

        assertThat(result.success()).isFalse();
        assertThat(result.errorMessage()).isEqualTo("Build failed");
        assertThat(result.results()).isEqualTo(results);
        assertThat(result.duration()).isEqualTo(duration);
        assertThat(result.reportPath()).isEmpty();
    }

    @Test
    void failure_withoutResults_createsFailedResult() {
        Duration duration = Duration.ofSeconds(2);

        PlatformAnalysisResult result = PlatformAnalysisResult.failure("Timeout", duration);

        assertThat(result.success()).isFalse();
        assertThat(result.errorMessage()).isEqualTo("Timeout");
        assertThat(result.results()).isEmpty();
        assertThat(result.duration()).isEqualTo(duration);
        assertThat(result.reportPath()).isEmpty();
    }

    @Test
    void getResult_existingKey_returnsOptionalWithValue() {
        Map<String, Object> results = Map.of("build", "success", "count", 10);
        PlatformAnalysisResult result = PlatformAnalysisResult.success(results, Duration.ZERO);

        Optional<String> build = result.getResult("build");
        Optional<Integer> count = result.getResult("count");

        assertThat(build).isPresent().contains("success");
        assertThat(count).isPresent().contains(10);
    }

    @Test
    void getResult_missingKey_returnsEmptyOptional() {
        PlatformAnalysisResult result = PlatformAnalysisResult.success(Map.of(), Duration.ZERO);

        Optional<String> missing = result.getResult("nonexistent");

        assertThat(missing).isEmpty();
    }

    @Test
    void getResult_nullValue_returnsEmptyOptional() {
        Map<String, Object> results = new java.util.HashMap<>();
        results.put("key", null);
        PlatformAnalysisResult result = PlatformAnalysisResult.success(results, Duration.ZERO);

        Optional<String> value = result.getResult("key");

        assertThat(value).isEmpty();
    }

    @Test
    void hasResult_existingKey_returnsTrue() {
        PlatformAnalysisResult result = PlatformAnalysisResult.success(Map.of("key", "value"), Duration.ZERO);

        assertThat(result.hasResult("key")).isTrue();
    }

    @Test
    void hasResult_missingKey_returnsFalse() {
        PlatformAnalysisResult result = PlatformAnalysisResult.success(Map.of(), Duration.ZERO);

        assertThat(result.hasResult("key")).isFalse();
    }

    @Test
    void record_components_areAccessible() {
        Map<String, Object> results = Map.of("test", "data");
        Duration duration = Duration.ofMinutes(1);

        PlatformAnalysisResult result = PlatformAnalysisResult.success(results, duration);

        assertThat(result.success()).isTrue();
        assertThat(result.errorMessage()).isNull();
        assertThat(result.results()).isEqualTo(results);
        assertThat(result.duration()).isEqualTo(duration);
        assertThat(result.reportPath()).isEmpty();
    }
}