package com.backendmcp.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class BuildSystemTest {

    @TempDir
    Path tempDir;

    @Test
    void detect_mavenProject_returnsMaven() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));

        BuildSystem detected = BuildSystem.detect(tempDir);

        assertThat(detected).isEqualTo(BuildSystem.MAVEN);
    }

    @Test
    void detect_gradleKotlinDsl_returnsGradleKotlinDsl() throws Exception {
        Files.createFile(tempDir.resolve("build.gradle.kts"));

        BuildSystem detected = BuildSystem.detect(tempDir);

        assertThat(detected).isEqualTo(BuildSystem.GRADLE_KOTLIN_DSL);
    }

    @Test
    void detect_gradleGroovyDsl_returnsGradleGroovyDsl() throws Exception {
        Files.createFile(tempDir.resolve("build.gradle"));

        BuildSystem detected = BuildSystem.detect(tempDir);

        assertThat(detected).isEqualTo(BuildSystem.GRADLE_GROOVY_DSL);
    }

    @Test
    void detect_noBuildFile_returnsUnknown() throws Exception {
        BuildSystem detected = BuildSystem.detect(tempDir);

        assertThat(detected).isEqualTo(BuildSystem.UNKNOWN);
    }

    @Test
    void detect_priority_mavenOverGradle() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));
        Files.createFile(tempDir.resolve("build.gradle.kts"));
        Files.createFile(tempDir.resolve("build.gradle"));

        BuildSystem detected = BuildSystem.detect(tempDir);

        assertThat(detected).isEqualTo(BuildSystem.MAVEN);
    }

    @Test
    void detect_priority_gradleKotlinOverGroovy() throws Exception {
        Files.createFile(tempDir.resolve("build.gradle.kts"));
        Files.createFile(tempDir.resolve("build.gradle"));

        BuildSystem detected = BuildSystem.detect(tempDir);

        assertThat(detected).isEqualTo(BuildSystem.GRADLE_KOTLIN_DSL);
    }

    @Test
    void detectOrNone_maven_returnsOptionalOfMaven() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));

        Optional<BuildSystem> result = BuildSystem.detectOrNone(tempDir);

        assertThat(result).isPresent();
        assertThat(result.get()).isEqualTo(BuildSystem.MAVEN);
    }

    @Test
    void detectOrNone_unknown_returnsEmpty() throws Exception {
        Optional<BuildSystem> result = BuildSystem.detectOrNone(tempDir);

        assertThat(result).isEmpty();
    }

    @Test
    void maven_getMarkerFile_returnsPomXml() {
        assertThat(BuildSystem.MAVEN.getMarkerFile()).isEqualTo("pom.xml");
    }

    @Test
    void maven_getCommand_returnsMvn() {
        assertThat(BuildSystem.MAVEN.getCommand()).isEqualTo("mvn");
    }

    @Test
    void gradleKotlinDsl_getMarkerFile_returnsBuildGradleKts() {
        assertThat(BuildSystem.GRADLE_KOTLIN_DSL.getMarkerFile()).isEqualTo("build.gradle.kts");
    }

    @Test
    void gradleKotlinDsl_getCommand_returnsGradle() {
        assertThat(BuildSystem.GRADLE_KOTLIN_DSL.getCommand()).isEqualTo("gradle");
    }

    @Test
    void gradleGroovyDsl_getMarkerFile_returnsBuildGradle() {
        assertThat(BuildSystem.GRADLE_GROOVY_DSL.getMarkerFile()).isEqualTo("build.gradle");
    }

    @Test
    void gradleGroovyDsl_getCommand_returnsGradle() {
        assertThat(BuildSystem.GRADLE_GROOVY_DSL.getCommand()).isEqualTo("gradle");
    }

    @Test
    void unknown_getMarkerFile_returnsEmptyString() {
        assertThat(BuildSystem.UNKNOWN.getMarkerFile()).isEmpty();
    }

    @Test
    void unknown_getCommand_returnsEmptyString() {
        assertThat(BuildSystem.UNKNOWN.getCommand()).isEmpty();
    }
}