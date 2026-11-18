package com.backendmcp.mcp;

import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.ConfigValidator;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.incremental.CacheManager;
import com.backendmcp.incremental.AnalysisCache;
import com.backendmcp.platform.BuildResult;
import com.backendmcp.platform.PlatformAnalyzer;
import com.backendmcp.platform.PlatformAnalysisResult;
import com.backendmcp.platform.ProjectBuilder;
import com.backendmcp.platform.TargetProject;
import com.backendmcp.tracing.TracingRunner;
import com.backendmcp.ui.VaadinUITester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class InfrastructureConsolidatedConfigTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        createSpringBootProject();
    }

    private void createSpringBootProject() throws Exception {
        Path backend = tempDir.resolve("spring-project");
        Path srcMain = backend.resolve("src/main/java/com/example");
        Files.createDirectories(srcMain);

        Files.writeString(srcMain.resolve("Application.java"), """
            package com.example;
            import org.springframework.boot.SpringApplication;
            import org.springframework.boot.autoconfigure.SpringBootApplication;
            @SpringBootApplication
            public class Application {
                public static void main(String[] args) { SpringApplication.run(Application.class, args); }
            }
            """);

        Files.writeString(srcMain.resolve("User.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            @Entity
            public class User {
                @Id @GeneratedValue private Long id;
                private String name;
                private String email;
            }
            """);

        Files.writeString(backend.resolve("pom.xml"), """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>test-project</artifactId>
                <version>1.0.0</version>
                <parent>
                    <groupId>org.springframework.boot</groupId>
                    <artifactId>spring-boot-starter-parent</artifactId>
                    <version>3.5.16</version>
                </parent>
                <dependencies>
                    <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-starter-web</artifactId>
                    </dependency>
                    <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-starter-data-jpa</artifactId>
                    </dependency>
                    <dependency>
                        <groupId>com.h2database</groupId>
                        <artifactId>h2</artifactId>
                        <scope>runtime</scope>
                    </dependency>
                </dependencies>
            </project>
            """);
    }

    @Test
    void configValidate() throws Exception {
        ConfigValidator.ValidationResult result = ConfigValidator.validate(tempDir.resolve("spring-project"), null);
        assertNotNull(result);
    }

    @Test
    void configView() throws Exception {
        Path configFile = tempDir.resolve("spring-project").resolve("drift-inspector.yaml");
        Files.writeString(configFile, """
            backendRoot: "."
            vaadinRoot: "."
            """);
        
        String content = Files.readString(configFile);
        assertTrue(content.contains("backendRoot"));
    }

    @Test
    void cacheStats() throws Exception {
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(cacheDir);
        
        CacheManager.CacheStats stats = CacheManager.stats(cacheDir);
        assertNotNull(stats);
    }

    @Test
    void cacheClear() throws Exception {
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(cacheDir);
        
        CacheManager.CacheClearResult result = CacheManager.clear(cacheDir);
        assertNotNull(result);
    }

    @Test
    void buildAndTestCompile() throws Exception {
        TargetProject project = TargetProject.discover(tempDir.resolve("spring-project"))
            .orElseThrow(() -> new IllegalStateException("No recognized build system"));
        
        BuildResult result = project.builder().compile();
        assertNotNull(result);
    }

    @Test
    void platformAnalysis() throws Exception {
        Path backend = tempDir.resolve("spring-project");
        DriftInspectorConfig config = new DriftInspectorConfig();
        
        PlatformAnalyzer.Builder builder = PlatformAnalyzer.forBackend(backend);
        builder.timeout(java.time.Duration.ofMinutes(5));
        PlatformAnalysisResult result = builder.build().analyze();
        
        assertNotNull(result);
    }

    @Test
    void analysisCache() throws Exception {
        AnalysisCache cache = com.backendmcp.incremental.AnalysisCache.createDefault(tempDir);
        
        CacheManager.CacheStats stats = CacheManager.stats(tempDir.resolve(".analysis-cache"));
        assertNotNull(stats);
        
        cache.close();
    }
}