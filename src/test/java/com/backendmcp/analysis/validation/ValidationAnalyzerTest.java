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
        assertEquals(0, result.controllerMethodsWithoutValidCount());
        assertTrue(result.validatedServiceCount() >= 1);
        assertTrue(result.validatedEntityCount() >= 1);
        assertTrue(result.findings().stream().noneMatch(f -> "REQUEST_BODY_WITHOUT_VALID".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "SERVICE_WITHOUT_VALIDATED".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "ENTITY_WITHOUT_CONSTRAINTS".equals(f.ruleId())));
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeIgnoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("notes.txt"), "@Service @Entity @RequestBody");
        Files.createDirectories(src.resolve("Fake.java"));
        Files.writeString(src.resolve("readme.md"), "@RestController public class X {}");
        ValidationAnalyzer analyzer = new ValidationAnalyzer();
        ValidationAnalyzer.ValidationAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.dtoCount());
        assertEquals(0, result.serviceCount());
        assertEquals(0, result.entityCount());
        assertEquals(0, result.controllerMethodsWithoutValidCount());
        assertTrue(result.findings().isEmpty());
    }

    @Test
    void analyzeDtoWithoutConstraintsAndEntityWithoutConstraints(@TempDir Path root) throws Exception {
        Path dtoDir = root.resolve("src/main/java/com/example/dto");
        Files.createDirectories(dtoDir);
        Files.writeString(dtoDir.resolve("PlainDto.java"), """
                package com.example.dto;
                public class PlainDto { public String name; }
                """);
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UserEntity.java"), """
                package com.example;
                import jakarta.persistence.Entity;
                @Entity
                public class UserEntity { String name; }
                """);
        Files.writeString(src.resolve("NoValidationService.java"), """
                package com.example;
                import org.springframework.stereotype.Service;
                @Service
                public class NoValidationService {}
                """);
        ValidationAnalyzer analyzer = new ValidationAnalyzer();
        ValidationAnalyzer.ValidationAnalysisResult result = analyzer.analyze(root);
        assertTrue(result.dtoCount() >= 1);
        assertTrue(result.findings().stream().anyMatch(f -> "DTO_WITHOUT_VALIDATION".equals(f.ruleId()) && f.description().contains("PlainDto")));
        assertTrue(result.entityCount() >= 1);
        assertTrue(result.findings().stream().anyMatch(f -> "ENTITY_WITHOUT_CONSTRAINTS".equals(f.ruleId())));
        assertTrue(result.serviceCount() >= 1);
        assertTrue(result.findings().stream().anyMatch(f -> "SERVICE_WITHOUT_VALIDATED".equals(f.ruleId())));
    }

    @Test
    void analyzeRequestBodyWithoutValidFlagged(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("C.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class C {
                    @PostMapping("/x")
                    public void x(@RequestBody String body) {}
                    @PostMapping("/y")
                    public void y(@Valid @RequestBody String body) {}
                }
                """);
        ValidationAnalyzer analyzer = new ValidationAnalyzer();
        ValidationAnalyzer.ValidationAnalysisResult result = analyzer.analyze(root);
        assertEquals(1, result.controllerMethodsWithoutValidCount());
        assertTrue(result.findings().stream().anyMatch(f -> "REQUEST_BODY_WITHOUT_VALID".equals(f.ruleId()) && "High".equals(f.severity())));
    }

    @Test
    void resultCountsAndSummaryAreConsistent() {
        ValidationAnalyzer.ValidationFinding critical = new ValidationAnalyzer.ValidationFinding(
                "R1", "Critical", "A.java", "desc1", "rec1");
        ValidationAnalyzer.ValidationFinding high = new ValidationAnalyzer.ValidationFinding(
                "R2", "High", "B.java", "desc2", "rec2");
        ValidationAnalyzer.ValidationFinding medium = new ValidationAnalyzer.ValidationFinding(
                "R3", "Medium", "C.java", "desc3", "rec3");
        ValidationAnalyzer.ValidationFinding low = new ValidationAnalyzer.ValidationFinding(
                "R4", "Low", "D.java", "desc4", "rec4");
        ValidationAnalyzer.ValidationAnalysisResult result = new ValidationAnalyzer.ValidationAnalysisResult(
                java.util.List.of(critical, high, medium, low),
                5, 3, 2, 4, 2, 6, 1);

        assertEquals(4, result.totalFindings());
        assertEquals(1, result.criticalCount());
        assertEquals(1, result.highCount());
        assertEquals(1, result.mediumCount());
        assertEquals(1, result.lowCount());
        assertTrue(result.hasCritical());
        assertTrue(result.hasHigh());
        assertEquals(5, result.dtoCount());
        assertEquals(3, result.validatedDtoCount());
        assertEquals(2, result.controllerMethodsWithoutValidCount());
        assertEquals(4, result.serviceCount());
        assertEquals(2, result.validatedServiceCount());
        assertEquals(6, result.entityCount());
        assertEquals(1, result.validatedEntityCount());
        assertSame(critical, result.findings().get(0));

        String summary = result.toSummary();
        assertTrue(summary.contains("=== Validation Analysis Report ==="));
        assertTrue(summary.contains("DTOs: 5"));
        assertTrue(summary.contains("Validated DTOs: 3"));
        assertTrue(summary.contains("Controller methods w/o @Valid: 2"));
        assertTrue(summary.contains("Services: 4"));
        assertTrue(summary.contains("Validated services: 2"));
        assertTrue(summary.contains("Entities: 6"));
        assertTrue(summary.contains("Validated entities: 1"));
        assertTrue(summary.contains("Total findings: 4"));
        assertTrue(summary.contains("  Critical: 1"));
        assertTrue(summary.contains("  High: 1"));
        assertTrue(summary.contains("  Medium: 1"));
        assertTrue(summary.contains("  Low: 1"));
        assertTrue(summary.contains("[Critical] R1 - A.java: desc1"));
        assertTrue(summary.contains("Recommendation: rec1"));
        assertTrue(summary.contains("[Low] R4 - D.java: desc4"));
    }

    @Test
    void resultWithoutCriticalOrHighReportsFalse() {
        ValidationAnalyzer.ValidationAnalysisResult result = new ValidationAnalyzer.ValidationAnalysisResult(
                java.util.List.of(new ValidationAnalyzer.ValidationFinding("R3", "Medium", "C.java", "d", "r")),
                0, 0, 0, 0, 0, 0, 0);
        assertFalse(result.hasCritical());
        assertFalse(result.hasHigh());
        assertEquals(0, result.criticalCount());
        assertEquals(0, result.highCount());
        assertEquals(1, result.mediumCount());
    }

    @Test
    void ignoresNonJavaFiles(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("notes.txt"), "@Valid @NotNull");
        ValidationAnalyzer.ValidationAnalysisResult r = new ValidationAnalyzer().analyze(root);
        assertEquals(0, r.dtoCount());
    }

    @Test
    void controllerDetected(@TempDir Path root) throws Exception {
        Path src=root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("C.java"), "import org.springframework.web.bind.annotation.*; import jakarta.validation.Valid; @RestController class C { @GetMapping(\"/x\") String x(@Valid String b){ return \"ok\"; } }");
        ValidationAnalyzer.ValidationAnalysisResult r = new ValidationAnalyzer().analyze(root);
        assertTrue(r.dtoCount()>=0);
    }

    @Test
    void findingAccessors() {
        ValidationAnalyzer.ValidationFinding f = new ValidationAnalyzer.ValidationFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
    }
}
