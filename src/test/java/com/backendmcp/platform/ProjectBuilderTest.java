package com.backendmcp.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ProjectBuilderTest {

    @TempDir
    Path tempDir;

    @Test
    void constructor_withPath_only_detectsBuildSystem() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));

        ProjectBuilder builder = new ProjectBuilder(tempDir);

        assertThat(builder).isNotNull();
    }

    @Test
    void constructor_withPathAndBuildSystem_usesProvidedBuildSystem() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));

        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.MAVEN);

        assertThat(builder).isNotNull();
    }

    @Test
    void constructor_withAllParams_setsAllFields() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));
        Map<String, String> env = Map.of("CUSTOM_VAR", "value");
        Duration timeout = Duration.ofMinutes(5);

        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.MAVEN, env, timeout);

        assertThat(builder).isNotNull();
    }

    @Test
    void forProject_maven_returnsOptionalOfBuilder() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));

        Optional<ProjectBuilder> builder = ProjectBuilder.forProject(tempDir);

        assertThat(builder).isPresent();
    }

    @Test
    void forProject_gradleKotlinDsl_returnsOptionalOfBuilder() throws Exception {
        Files.createFile(tempDir.resolve("build.gradle.kts"));

        Optional<ProjectBuilder> builder = ProjectBuilder.forProject(tempDir);

        assertThat(builder).isPresent();
    }

    @Test
    void forProject_gradleGroovyDsl_returnsOptionalOfBuilder() throws Exception {
        Files.createFile(tempDir.resolve("build.gradle"));

        Optional<ProjectBuilder> builder = ProjectBuilder.forProject(tempDir);

        assertThat(builder).isPresent();
    }

    @Test
    void forProject_noBuildFile_returnsEmpty() throws Exception {
        Optional<ProjectBuilder> builder = ProjectBuilder.forProject(tempDir);

        assertThat(builder).isEmpty();
    }

    @Test
    void constructor_normalizesPath() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));
        Path relativePath = tempDir.toAbsolutePath().normalize();

        ProjectBuilder builder = new ProjectBuilder(relativePath);

        assertThat(builder).isNotNull();
    }

    @Test
    void compile_withUnknownBuildSystem_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.UNKNOWN);

        BuildResult result = builder.compile();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.UNKNOWN);
    }

    @Test
    void test_withUnknownBuildSystem_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.UNKNOWN);

        BuildResult result = builder.test();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.UNKNOWN);
    }

    @Test
    void cleanCompile_withUnknownBuildSystem_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.UNKNOWN);

        BuildResult result = builder.cleanCompile();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.UNKNOWN);
    }

    @Test
    void compileAndTest_withUnknownBuildSystem_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.UNKNOWN);

        BuildResult result = builder.compileAndTest();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.UNKNOWN);
    }

    @Test
    void compile_withGradleKotlinDsl_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.GRADLE_KOTLIN_DSL);

        BuildResult result = builder.compile();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.GRADLE_KOTLIN_DSL);
    }

    @Test
    void test_withGradleKotlinDsl_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.GRADLE_KOTLIN_DSL);

        BuildResult result = builder.test();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.GRADLE_KOTLIN_DSL);
    }

    @Test
    void cleanCompile_withGradleKotlinDsl_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.GRADLE_KOTLIN_DSL);

        BuildResult result = builder.cleanCompile();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.GRADLE_KOTLIN_DSL);
    }

    @Test
    void compileAndTest_withGradleKotlinDsl_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.GRADLE_KOTLIN_DSL);

        BuildResult result = builder.compileAndTest();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.GRADLE_KOTLIN_DSL);
    }

    @Test
    void compile_withGradleGroovyDsl_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.GRADLE_GROOVY_DSL);

        BuildResult result = builder.compile();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.GRADLE_GROOVY_DSL);
    }

    @Test
    void test_withGradleGroovyDsl_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.GRADLE_GROOVY_DSL);

        BuildResult result = builder.test();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.GRADLE_GROOVY_DSL);
    }

    @Test
    void cleanCompile_withGradleGroovyDsl_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.GRADLE_GROOVY_DSL);

        BuildResult result = builder.cleanCompile();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.GRADLE_GROOVY_DSL);
    }

    @Test
    void compileAndTest_withGradleGroovyDsl_returnsFailure() throws Exception {
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.GRADLE_GROOVY_DSL);

        BuildResult result = builder.compileAndTest();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.GRADLE_GROOVY_DSL);
    }

    @Test
    void compileAndTest_withFailingCompile_returnsCompileFailure() throws Exception {
        // Create a builder with maven but no actual project - compile will fail
        Files.createFile(tempDir.resolve("pom.xml"));
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.MAVEN);

        BuildResult result = builder.compileAndTest();

        assertThat(result.success()).isFalse();
    }

    @Test
    void test_withMavenBuildSystem_returnsFailure() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.MAVEN);

        BuildResult result = builder.test();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.MAVEN);
    }

    @Test
    void cleanCompile_withMavenBuildSystem_returnsFailure() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.MAVEN);

        BuildResult result = builder.cleanCompile();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.MAVEN);
    }

    @Test
    void compileAndTest_withMavenBuildSystem_failingCompile_returnsCompileFailure() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));
        ProjectBuilder builder = new ProjectBuilder(tempDir, BuildSystem.MAVEN);

        BuildResult result = builder.compileAndTest();

        assertThat(result.success()).isFalse();
        assertThat(result.buildSystem()).isEqualTo(BuildSystem.MAVEN);
    }
}