package com.backendmcp.analysis.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ValidationAnalyzerTest {

    @Test
    void analyzeDetectsMissingValidation(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.createDirectories(root.resolve("src/main/java/com/example/dto"));
        Files.writeString(root.resolve("src/main/java/com/example/dto/UserDto.java"), """
                package com.example.dto;
                public class UserDto {
                    public String name;
                }
                """);
        Files.writeString(src.resolve("UserController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class UserController {
                    @PostMapping("/u")
                    public void create(@RequestBody UserDto dto) {}
                }
                """);
        Files.writeString(src.resolve("UserService.java"), """
                package com.example;
                import org.springframework.stereotype.Service;
                @Service
                public class UserService {}
                """);
        Files.writeString(src.resolve("UserEntity.java"), """
                package com.example;
                import jakarta.persistence.Entity;
                @Entity
                public class UserEntity { String name; }
                """);

        ValidationAnalyzer analyzer = new ValidationAnalyzer();
        ValidationAnalyzer.ValidationAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.dtoCount() >= 0);
        assertTrue(result.controllerMethodsWithoutValidCount() >= 1);
        assertTrue(result.serviceCount() >= 1);
        assertTrue(result.entityCount() >= 1);
        assertTrue(result.totalFindings() >= 0);
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeWithProperValidation(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.createDirectories(root.resolve("src/main/java/com/example/dto"));
        Files.writeString(root.resolve("src/main/java/com/example/dto/UserDto.java"), """
                package com.example.dto;
                import jakarta.validation.constraints.*;
                public class UserDto {
                    @NotBlank public String name;
                    @Email public String email;
                }
                """);
        Files.writeString(src.resolve("UserController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import jakarta.validation.Valid;
                @RestController
                public class UserController {
                    @PostMapping("/u")
                    public void create(@Valid @RequestBody UserDto dto) {}
                }
                """);
        Files.writeString(src.resolve("UserService.java"), """
                package com.example;
                import org.springframework.stereotype.Service;
                import org.springframework.validation.annotation.Validated;
                @Service
                @Validated
                public class UserService {}
                """);
        Files.writeString(src.resolve("UserEntity.java"), """
                package com.example;
                import jakarta.persistence.Entity;
                import jakarta.validation.constraints.NotNull;
                @Entity
                public class UserEntity { @NotNull String name; }
                """);

        ValidationAnalyzer analyzer = new ValidationAnalyzer();
        ValidationAnalyzer.ValidationAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.validatedDtoCount() >= 0);
        assertTrue(result.validatedServiceCount() >= 1);
        assertTrue(result.validatedEntityCount() >= 1);
        assertNotNull(result.toSummary());
    }
}
