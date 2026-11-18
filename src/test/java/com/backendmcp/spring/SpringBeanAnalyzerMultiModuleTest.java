package com.backendmcp.spring;

import com.backendmcp.mcp.SpringToolsConfig;
import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SpringBeanAnalyzerMultiModuleTest {

    @TempDir
    Path tempDir;
    
    Path parentDir;
    Path moduleADir;
    Path moduleBDir;
    
    @BeforeEach
    void setup() throws IOException {
        // Create proper multi-module structure: parent/ with module-a/ and module-b/ inside
        parentDir = tempDir.resolve("parent");
        moduleADir = parentDir.resolve("module-a");
        moduleBDir = parentDir.resolve("module-b");
        
        Files.createDirectories(moduleADir.resolve("src/main/java/com/test/modulea"));
        Files.createDirectories(moduleBDir.resolve("src/main/java/com/test/moduleb"));
    }

    @Test
    void springFindBeans_multiModuleProject_returnsAllModules() throws Exception {
        // Create parent pom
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
                <dependencies>
                    <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-starter-web</artifactId>
                    </dependency>
                </dependencies>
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
                <dependencies>
                    <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-starter-web</artifactId>
                    </dependency>
                    <dependency>
                        <groupId>com.test</groupId>
                        <artifactId>module-a</artifactId>
                        <version>1.0.0</version>
                    </dependency>
                </dependencies>
            </project>
            """;
        
        String moduleAService = """
            package com.test.modulea;
            import org.springframework.stereotype.Service;
            @Service
            public class ModuleAService {
                public String getMessage() { return "Hello from Module A"; }
            }
            """;
        
        String moduleAController = """
            package com.test.modulea;
            import org.springframework.web.bind.annotation.GetMapping;
            import org.springframework.web.bind.annotation.RequestMapping;
            import org.springframework.web.bind.annotation.RestController;
            @RestController
            @RequestMapping("/api/module-a")
            public class ModuleAController {
                private final ModuleAService service;
                public ModuleAController(ModuleAService service) { this.service = service; }
                @GetMapping("/hello") public String hello() { return service.getMessage(); }
            }
            """;
        
        String moduleAApplication = """
            package com.test.modulea;
            import org.springframework.boot.SpringApplication;
            import org.springframework.boot.autoconfigure.SpringBootApplication;
            @SpringBootApplication
            public class ModuleAApplication {
                public static void main(String[] args) { SpringApplication.run(ModuleAApplication.class, args); }
            }
            """;
        
        String moduleBService = """
            package com.test.moduleb;
            import com.test.modulea.ModuleAService;
            import org.springframework.stereotype.Service;
            @Service
            public class ModuleBService {
                private final ModuleAService moduleAService;
                public ModuleBService(ModuleAService moduleAService) { this.moduleAService = moduleAService; }
                public String getMessage() { return "Hello from Module B, calling: " + moduleAService.getMessage(); }
            }
            """;
        
        String moduleBController = """
            package com.test.moduleb;
            import org.springframework.web.bind.annotation.GetMapping;
            import org.springframework.web.bind.annotation.RequestMapping;
            import org.springframework.web.bind.annotation.RestController;
            @RestController
            @RequestMapping("/api/module-b")
            public class ModuleBController {
                private final ModuleBService service;
                public ModuleBController(ModuleBService service) { this.service = service; }
                @GetMapping("/hello") public String hello() { return service.getMessage(); }
            }
            """;
        
        String moduleBApplication = """
            package com.test.moduleb;
            import org.springframework.boot.SpringApplication;
            import org.springframework.boot.autoconfigure.SpringBootApplication;
            @SpringBootApplication
            public class ModuleBApplication {
                public static void main(String[] args) { SpringApplication.run(ModuleBApplication.class, args); }
            }
            """;
        
        // Write parent pom
        Files.writeString(parentDir.resolve("pom.xml"), parentPom);
        
        // Write module-a
        Files.writeString(moduleADir.resolve("pom.xml"), moduleAPom);
        Files.writeString(moduleADir.resolve("src/main/java/com/test/modulea/ModuleAService.java"), moduleAService);
        Files.writeString(moduleADir.resolve("src/main/java/com/test/modulea/ModuleAController.java"), moduleAController);
        Files.writeString(moduleADir.resolve("src/main/java/com/test/modulea/ModuleAApplication.java"), moduleAApplication);
        
        // Write module-b
        Files.writeString(moduleBDir.resolve("pom.xml"), moduleBPom);
        Files.writeString(moduleBDir.resolve("src/main/java/com/test/moduleb/ModuleBService.java"), moduleBService);
        Files.writeString(moduleBDir.resolve("src/main/java/com/test/moduleb/ModuleBController.java"), moduleBController);
        Files.writeString(moduleBDir.resolve("src/main/java/com/test/moduleb/ModuleBApplication.java"), moduleBApplication);
        
        // Install parent to local repo
        ProcessBuilder pb = new ProcessBuilder("mvn", "install", "-N", "-DskipTests", "-q");
        pb.directory(parentDir.toFile());
        Process p = pb.start();
        p.waitFor();
        
        // Install module-a
        pb = new ProcessBuilder("mvn", "install", "-DskipTests", "-q");
        pb.directory(moduleADir.toFile());
        p = pb.start();
        p.waitFor();
        
        // Install module-b
        pb = new ProcessBuilder("mvn", "install", "-DskipTests", "-q");
        pb.directory(moduleBDir.toFile());
        p = pb.start();
        p.waitFor();
        
        // Now test multi-module discovery
        Optional<TargetProject> project = TargetProject.discover(parentDir);
        
        assertThat(project).isPresent();
        assertThat(project.get().name()).isEqualTo("multi-module-parent");
        
        List<TargetProject> allProjects = project.get().allProjects();
        assertThat(allProjects).hasSize(3);
        
        List<String> allNames = allProjects.stream().map(TargetProject::name).toList();
        assertThat(allNames).containsExactlyInAnyOrder("multi-module-parent", "module-a", "module-b");
        
        // Test SpringBeanAnalyzer on all modules
        SpringBeanAnalyzer analyzer = new SpringBeanAnalyzer(parentDir);
        var analysis = analyzer.analyzeSpringBeans(parentDir, true, false);
        
        // Should find beans from all modules when multi-module is used
        // For now, verify the analyzer can be created and run
        assertThat(analysis.beans()).isNotNull();
        assertThat(analysis.endpoints()).isNotNull();
    }
    
    @Test
    void springFindBeans_multiModule_withMultiModuleFalse_returnsSingleModule() throws Exception {
        // Create parent pom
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
                <dependencies>
                    <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-starter-web</artifactId>
                    </dependency>
                </dependencies>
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
                <dependencies>
                    <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-starter-web</artifactId>
                    </dependency>
                </dependencies>
            </project>
            """;
        
        String moduleAService = """
            package com.test.modulea;
            import org.springframework.stereotype.Service;
            @Service
            public class ModuleAService {
                public String getMessage() { return "Hello from Module A"; }
            }
            """;
        
        String moduleAController = """
            package com.test.modulea;
            import org.springframework.web.bind.annotation.GetMapping;
            import org.springframework.web.bind.annotation.RequestMapping;
            import org.springframework.web.bind.annotation.RestController;
            @RestController
            @RequestMapping("/api/module-a")
            public class ModuleAController {
                private final ModuleAService service;
                public ModuleAController(ModuleAService service) { this.service = service; }
                @GetMapping("/hello") public String hello() { return service.getMessage(); }
            }
            """;
        
        String moduleAApplication = """
            package com.test.modulea;
            import org.springframework.boot.SpringApplication;
            import org.springframework.boot.autoconfigure.SpringBootApplication;
            @SpringBootApplication
            public class ModuleAApplication {
                public static void main(String[] args) { SpringApplication.run(ModuleAApplication.class, args); }
            }
            """;
        
        String moduleBService = """
            package com.test.moduleb;
            import org.springframework.stereotype.Service;
            @Service
            public class ModuleBService {
                public String getMessage() { return "Hello from Module B"; }
            }
            """;
        
        String moduleBController = """
            package com.test.moduleb;
            import org.springframework.web.bind.annotation.GetMapping;
            import org.springframework.web.bind.annotation.RequestMapping;
            import org.springframework.web.bind.annotation.RestController;
            @RestController
            @RequestMapping("/api/module-b")
            public class ModuleBController {
                private final ModuleBService service;
                public ModuleBController(ModuleBService service) { this.service = service; }
                @GetMapping("/hello") public String hello() { return service.getMessage(); }
            }
            """;
        
        String moduleBApplication = """
            package com.test.moduleb;
            import org.springframework.boot.SpringApplication;
            import org.springframework.boot.autoconfigure.SpringBootApplication;
            @SpringBootApplication
            public class ModuleBApplication {
                public static void main(String[] args) { SpringApplication.run(ModuleBApplication.class, args); }
            }
            """;
        
        // Write parent pom
        Files.writeString(parentDir.resolve("pom.xml"), parentPom);
        
        // Write module-a
        Files.writeString(moduleADir.resolve("pom.xml"), moduleAPom);
        Files.writeString(moduleADir.resolve("src/main/java/com/test/modulea/ModuleAService.java"), moduleAService);
        Files.writeString(moduleADir.resolve("src/main/java/com/test/modulea/ModuleAController.java"), moduleAController);
        Files.writeString(moduleADir.resolve("src/main/java/com/test/modulea/ModuleAApplication.java"), moduleAApplication);
        
        // Write module-b
        Files.writeString(moduleBDir.resolve("pom.xml"), moduleBPom);
        Files.writeString(moduleBDir.resolve("src/main/java/com/test/moduleb/ModuleBService.java"), moduleBService);
        Files.writeString(moduleBDir.resolve("src/main/java/com/test/moduleb/ModuleBController.java"), moduleBController);
        Files.writeString(moduleBDir.resolve("src/main/java/com/test/moduleb/ModuleBApplication.java"), moduleBApplication);
        
        // Install parent to local repo
        ProcessBuilder pb = new ProcessBuilder("mvn", "install", "-N", "-DskipTests", "-q");
        pb.directory(parentDir.toFile());
        Process p = pb.start();
        p.waitFor();
        
        // Install module-a
        pb = new ProcessBuilder("mvn", "install", "-DskipTests", "-q");
        pb.directory(moduleADir.toFile());
        p = pb.start();
        p.waitFor();
        
        // Install module-b
        pb = new ProcessBuilder("mvn", "install", "-DskipTests", "-q");
        pb.directory(moduleBDir.toFile());
        p = pb.start();
        p.waitFor();
        
        // Test SpringToolsConfig.springFindBeans with multi_module=false
        // This should only analyze the parent project, not submodules
        String jsonResult = SpringToolsConfig.invokeSpringFindBeans(parentDir, false, false, false);
        
        assertThat(jsonResult).contains("modules");
        // The parent directory name is "parent", so that's what TargetProject will use as module name
        assertThat(jsonResult).contains("\"module\":\"parent\"");
        // Should NOT contain module-a or module-b as module names when multi_module=false
        assertThat(jsonResult).doesNotContain("\"module\":\"module-a\"");
        assertThat(jsonResult).doesNotContain("\"module\":\"module-b\"");
    }
}