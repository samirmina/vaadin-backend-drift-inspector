package com.backendmcp.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BuildResultTest {

    @TempDir
    Path tempDir;

    @Test
    void success_createsSuccessfulBuildResult() {
        BuildResult result = BuildResult.success(
            tempDir,
            BuildSystem.MAVEN,
            "stdout output",
            "stderr output",
            Duration.ofSeconds(10),
            List.of("com.example.ClassA", "com.example.ClassB"),
            List.of("com.example.TestClassA")
        );

        assertThat(result.success()).isTrue();
        assertThat(result.exitCode()).isZero();
        assertThat(result.stdout()).isEqualTo("stdout output");
        assertThat(result.stderr()).isEqualTo("stderr output");
        assertThat(result.duration()).isEqualTo(Duration.ofSeconds(10));
        assertThat(result.projectRoot()).isEqualTo(tempDir);
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.MAVEN);
        assertThat(result.compiledClasses()).containsExactly("com.example.ClassA", "com.example.ClassB");
        assertThat(result.testClasses()).containsExactly("com.example.TestClassA");
        assertThat(result.properties()).isEmpty();
    }

    @Test
    void failure_createsFailedBuildResult() {
        BuildResult result = BuildResult.failure(
            tempDir,
            BuildSystem.GRADLE_KOTLIN_DSL,
            "Compilation failed",
            Duration.ofSeconds(5)
        );

        assertThat(result.success()).isFalse();
        assertThat(result.exitCode()).isEqualTo(-1);
        assertThat(result.stdout()).isEmpty();
        assertThat(result.stderr()).isEqualTo("Compilation failed");
        assertThat(result.duration()).isEqualTo(Duration.ofSeconds(5));
        assertThat(result.projectRoot()).isEqualTo(tempDir);
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.GRADLE_KOTLIN_DSL);
        assertThat(result.compiledClasses()).isEmpty();
        assertThat(result.testClasses()).isEmpty();
        assertThat(result.properties()).isEmpty();
    }

    @Test
    void record_components_areAccessible() {
        BuildResult result = BuildResult.success(
            tempDir,
            BuildSystem.MAVEN,
            "out",
            "err",
            Duration.ofMillis(100),
            List.of("Class1"),
            List.of("Test1")
        );

        assertThat(result.success()).isTrue();
        assertThat(result.exitCode()).isZero();
        assertThat(result.stdout()).isEqualTo("out");
        assertThat(result.stderr()).isEqualTo("err");
        assertThat(result.duration()).isEqualTo(Duration.ofMillis(100));
        assertThat(result.projectRoot()).isEqualTo(tempDir);
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.MAVEN);
        assertThat(result.compiledClasses()).containsExactly("Class1");
        assertThat(result.testClasses()).containsExactly("Test1");
        assertThat(result.properties()).isEmpty();
    }

    @Test
    void success_withEmptyLists_works() {
        BuildResult result = BuildResult.success(
            tempDir,
            BuildSystem.MAVEN,
            "",
            "",
            Duration.ZERO,
            List.of(),
            List.of()
        );

        assertThat(result.success()).isTrue();
        assertThat(result.compiledClasses()).isEmpty();
        assertThat(result.testClasses()).isEmpty();
    }
}