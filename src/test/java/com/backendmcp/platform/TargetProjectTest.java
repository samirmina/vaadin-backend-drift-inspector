package com.backendmcp.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class TargetProjectTest {

    @TempDir
    Path tempDir;

    @Test
    void discover_mavenProject_returnsTargetProject() throws Exception {
        String pomContent = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>my-project</artifactId>
                <version>1.0.0</version>
            </project>
            """;
        Files.writeString(tempDir.resolve("pom.xml"), pomContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().buildSystem()).isEqualTo(BuildSystem.MAVEN);
        assertThat(project.get().name()).isEqualTo("my-project");
        assertThat(project.get().version()).isEqualTo("1.0.0");
    }

    @Test
    void discover_mavenProject_withModules_returnsModules() throws Exception {
        String pomContent = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>parent-project</artifactId>
                <version>1.0.0</version>
                <modules>
                    <module>module-a</module>
                    <module>module-b</module>
                </modules>
            </project>
            """;
        Files.writeString(tempDir.resolve("pom.xml"), pomContent);
        Files.createDirectories(tempDir.resolve("module-a"));
        Files.writeString(tempDir.resolve("module-a/pom.xml"), """
            <?xml version="1.0" encoding="UTF-8"?>
            <project><modelVersion>4.0.0</modelVersion><artifactId>module-a</artifactId></project>
            """);
        Files.createDirectories(tempDir.resolve("module-b"));
        Files.writeString(tempDir.resolve("module-b/pom.xml"), """
            <?xml version="1.0" encoding="UTF-8"?>
            <project><modelVersion>4.0.0</modelVersion><artifactId>module-b</artifactId></project>
            """);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().modules()).containsExactly("module-a", "module-b");
    }

    @Test
    void discover_mavenProject_missingModule_ignoresMissing() throws Exception {
        String pomContent = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>parent-project</artifactId>
                <version>1.0.0</version>
                <modules>
                    <module>existing-module</module>
                    <module>missing-module</module>
                </modules>
            </project>
            """;
        Files.writeString(tempDir.resolve("pom.xml"), pomContent);
        Files.createDirectories(tempDir.resolve("existing-module"));
        Files.writeString(tempDir.resolve("existing-module/pom.xml"), """
            <?xml version="1.0" encoding="UTF-8"?>
            <project><modelVersion>4.0.0</modelVersion><artifactId>existing-module</artifactId></project>
            """);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().modules()).containsExactly("existing-module");
    }

    @Test
    void discover_gradleKotlinDsl_returnsTargetProject() throws Exception {
        String gradleContent = """
            rootProject.name = "gradle-kotlin-project"
            version = "2.0.0"
            """;
        Files.writeString(tempDir.resolve("build.gradle.kts"), gradleContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().buildSystem()).isEqualTo(BuildSystem.GRADLE_KOTLIN_DSL);
        assertThat(project.get().name()).isEqualTo("gradle-kotlin-project");
        assertThat(project.get().version()).isEqualTo("2.0.0");
    }

    @Test
    void discover_gradleGroovyDsl_returnsTargetProject() throws Exception {
        String gradleContent = """
            rootProject.name = 'gradle-groovy-project'
            version = '3.0.0'
            """;
        Files.writeString(tempDir.resolve("build.gradle"), gradleContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().buildSystem()).isEqualTo(BuildSystem.GRADLE_GROOVY_DSL);
        assertThat(project.get().name()).isEqualTo("gradle-groovy-project");
        assertThat(project.get().version()).isEqualTo("3.0.0");
    }

    @Test
    void discover_noBuildFile_returnsEmpty() throws Exception {
        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isEmpty();
    }

    @Test
    void discover_maven_withoutArtifactId_usesDirectoryName() throws Exception {
        String pomContent = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <version>1.0.0</version>
            </project>
            """;
        Files.writeString(tempDir.resolve("pom.xml"), pomContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().name()).isEqualTo(tempDir.getFileName().toString());
    }

    @Test
    void discover_maven_withoutVersion_usesUnknown() throws Exception {
        String pomContent = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>my-project</artifactId>
            </project>
            """;
        Files.writeString(tempDir.resolve("pom.xml"), pomContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().version()).isEqualTo("unknown");
    }

    @Test
    void builder_returnsProjectBuilder() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));
        TargetProject project = TargetProject.discover(tempDir).orElseThrow();

        ProjectBuilder builder = project.builder();

        assertThat(builder).isNotNull();
    }

    @Test
    void builder_withTimeout_returnsProjectBuilderWithTimeout() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));
        TargetProject project = TargetProject.discover(tempDir).orElseThrow();

        ProjectBuilder builder = project.builder(java.time.Duration.ofMinutes(5));

        assertThat(builder).isNotNull();
    }

    @Test
    void record_components_areAccessible() throws Exception {
        String pomContent = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>test-project</artifactId>
                <version>1.2.3</version>
            </project>
            """;
        Files.writeString(tempDir.resolve("pom.xml"), pomContent);
        TargetProject project = TargetProject.discover(tempDir).orElseThrow();

        assertThat(project.root()).isEqualTo(tempDir.toAbsolutePath().normalize());
        assertThat(project.buildSystem()).isEqualTo(BuildSystem.MAVEN);
        assertThat(project.name()).isEqualTo("test-project");
        assertThat(project.version()).isEqualTo("1.2.3");
        assertThat(project.modules()).isEmpty();
        assertThat(project.properties()).isEmpty();
    }

    @Test
    void discover_gradleKotlinDsl_withoutRootProjectName_usesDirectoryName() throws Exception {
        String gradleContent = """
            version = "2.0.0"
            """;
        Files.writeString(tempDir.resolve("build.gradle.kts"), gradleContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().buildSystem()).isEqualTo(BuildSystem.GRADLE_KOTLIN_DSL);
        assertThat(project.get().name()).isEqualTo(tempDir.getFileName().toString());
        assertThat(project.get().version()).isEqualTo("2.0.0");
    }

    @Test
    void discover_gradleGroovyDsl_withoutRootProjectName_usesDirectoryName() throws Exception {
        String gradleContent = """
            version = '3.0.0'
            """;
        Files.writeString(tempDir.resolve("build.gradle"), gradleContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().buildSystem()).isEqualTo(BuildSystem.GRADLE_GROOVY_DSL);
        assertThat(project.get().name()).isEqualTo(tempDir.getFileName().toString());
        assertThat(project.get().version()).isEqualTo("3.0.0");
    }

    @Test
    void discover_gradleKotlinDsl_withoutVersion_usesUnknown() throws Exception {
        String gradleContent = """
            rootProject.name = "gradle-kotlin-project"
            """;
        Files.writeString(tempDir.resolve("build.gradle.kts"), gradleContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().buildSystem()).isEqualTo(BuildSystem.GRADLE_KOTLIN_DSL);
        assertThat(project.get().name()).isEqualTo("gradle-kotlin-project");
        assertThat(project.get().version()).isEqualTo("unknown");
    }

    @Test
    void discover_gradleGroovyDsl_withoutVersion_usesUnknown() throws Exception {
        String gradleContent = """
            rootProject.name = 'gradle-groovy-project'
            """;
        Files.writeString(tempDir.resolve("build.gradle"), gradleContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().buildSystem()).isEqualTo(BuildSystem.GRADLE_GROOVY_DSL);
        assertThat(project.get().name()).isEqualTo("gradle-groovy-project");
        assertThat(project.get().version()).isEqualTo("unknown");
    }

    @Test
    void discover_gradleKotlinDsl_withDifferentPropertyFormat() throws Exception {
        String gradleContent = """
            rootProject.name = 'kotlin-project'
            version = "1.5.0"
            """;
        Files.writeString(tempDir.resolve("build.gradle.kts"), gradleContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().name()).isEqualTo("kotlin-project");
        assertThat(project.get().version()).isEqualTo("1.5.0");
    }

    @Test
    void discover_gradleGroovyDsl_withDifferentPropertyFormat() throws Exception {
        String gradleContent = """
            rootProject.name = "groovy-project"
            version = '1.5.0'
            """;
        Files.writeString(tempDir.resolve("build.gradle"), gradleContent);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().name()).isEqualTo("groovy-project");
        assertThat(project.get().version()).isEqualTo("1.5.0");
    }

    @Test
    void discover_mavenMultiModule_discoversSubModules() throws Exception {
        String parentPom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.test</groupId>
                <artifactId>multi-module-parent</artifactId>
                <version>1.0.0</version>
                <packaging>pom</packaging>
                <modules>
                    <module>module-a</module>
                    <module>module-b</module>
                </modules>
            </project>
            """;
        String moduleAPom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <parent>
                    <groupId>com.test</groupId>
                    <artifactId>multi-module-parent</artifactId>
                    <version>1.0.0</version>
                </parent>
                <artifactId>module-a</artifactId>
            </project>
            """;
        String moduleBPom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <parent>
                    <groupId>com.test</groupId>
                    <artifactId>multi-module-parent</artifactId>
                    <version>1.0.0</version>
                </parent>
                <artifactId>module-b</artifactId>
            </project>
            """;
        
        Files.writeString(tempDir.resolve("pom.xml"), parentPom);
        Files.createDirectories(tempDir.resolve("module-a"));
        Files.writeString(tempDir.resolve("module-a/pom.xml"), moduleAPom);
        Files.createDirectories(tempDir.resolve("module-b"));
        Files.writeString(tempDir.resolve("module-b/pom.xml"), moduleBPom);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        assertThat(project.get().name()).isEqualTo("multi-module-parent");
        assertThat(project.get().subModules()).hasSize(2);
        
        List<TargetProject> allProjects = project.get().allProjects();
        assertThat(allProjects).hasSize(3); // parent + 2 modules
        
        List<String> allNames = allProjects.stream().map(TargetProject::name).toList();
        assertThat(allNames).containsExactlyInAnyOrder("multi-module-parent", "module-a", "module-b");
    }

    @Test
    void discover_mavenMultiModule_subModule_findsNestedModule() throws Exception {
        String parentPom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.test</groupId>
                <artifactId>parent</artifactId>
                <version>1.0.0</version>
                <packaging>pom</packaging>
                <modules>
                    <module>module-a</module>
                </modules>
            </project>
            """;
        String moduleAPom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <project>
                <modelVersion>4.0.0</modelVersion>
                <parent>
                    <groupId>com.test</groupId>
                    <artifactId>parent</artifactId>
                    <version>1.0.0</version>
                </parent>
                <artifactId>module-a</artifactId>
            </project>
            """;
        
        Files.writeString(tempDir.resolve("pom.xml"), parentPom);
        Files.createDirectories(tempDir.resolve("module-a"));
        Files.writeString(tempDir.resolve("module-a/pom.xml"), moduleAPom);

        Optional<TargetProject> project = TargetProject.discover(tempDir);

        assertThat(project).isPresent();
        Optional<TargetProject> subModule = project.get().subModule("module-a");
        assertThat(subModule).isPresent();
        assertThat(subModule.get().name()).isEqualTo("module-a");
    }
}