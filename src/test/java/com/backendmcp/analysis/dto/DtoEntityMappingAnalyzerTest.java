package com.backendmcp.analysis.dto;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DtoEntityMappingAnalyzerTest {

    @Test
    void emptyProject_producesResult(@TempDir Path root) {
        DtoEntityMappingAnalyzer analyzer = new DtoEntityMappingAnalyzer();
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.mapperClassCount());
        assertEquals(0, r.modelMapperClassCount());
        assertEquals(0, r.entityClassCount());
        assertEquals(0, r.dtoClassCount());
        assertEquals(0, r.manualMappingClassCount());
        assertEquals(0, r.circularRefClassCount());
        assertFalse(r.hasMapStruct());
        assertFalse(r.hasModelMapper());
        assertNotNull(r.findings());
        assertNotNull(r.toSummary());
        assertTrue(r.toSummary().contains("DTO-Entity Mapping"));
    }

    @Test
    void detectsEntitiesDtosManualMappingAndFindings(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("User.java"), """
                package com.example;
                import jakarta.persistence.Entity;
                @Entity
                public class User { private String name; public String getName(){return name;} public void setName(String n){name=n;} }
                """);
        Files.writeString(src.resolve("UserDTO.java"), """
                package com.example;
                public class UserDTO { private String name; public String getName(){return name;} public void setName(String n){name=n;} }
                """);
        Files.writeString(src.resolve("ManualMapper.java"), """
                package com.example;
                public class ManualMapper {
                    public UserDTO toDto(User u){ UserDTO d = new UserDTO(); d.setName(u.getName()); return d; }
                }
                """);
        Files.writeString(src.resolve("Cycle.java"), """
                package com.example;
                import com.fasterxml.jackson.annotation.JsonManagedReference;
                public class Cycle { @JsonManagedReference Object o; }
                """);

        DtoEntityMappingAnalyzer analyzer = new DtoEntityMappingAnalyzer();
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.entityClassCount() >= 1);
        assertTrue(r.dtoClassCount() >= 1);
        assertTrue(r.manualMappingClassCount() >= 1);
        assertTrue(r.circularRefClassCount() >= 1);
        assertTrue(r.totalFindings() >= 1); // manual mapping and/or missing mapper config
        String summary = r.toSummary();
        assertTrue(summary.contains("Entity classes"));
        for (DtoEntityMappingAnalyzer.DtoEntityMappingFinding f : r.findings()) {
            assertNotNull(f.ruleId());
            assertNotNull(f.severity());
            assertNotNull(f.filePath());
            assertNotNull(f.description());
            assertNotNull(f.recommendation());
        }
    }

    @Test
    void detectsMapStructAndModelMapper(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UserMapper.java"), """
                package com.example;
                import org.mapstruct.Mapper;
                @Mapper
                public interface UserMapper {}
                """);
        Files.writeString(src.resolve("Cfg.java"), """
                package com.example;
                public class Cfg { org.modelmapper.ModelMapper mm = new org.modelmapper.ModelMapper(); }
                """);
        DtoEntityMappingAnalyzer analyzer = new DtoEntityMappingAnalyzer();
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.mapperClassCount() >= 1 || r.hasMapStruct());
        assertTrue(r.modelMapperClassCount() >= 1 || r.hasModelMapper());
        assertNotNull(r.toSummary());
    }

    @Test
    void findingAndCountersAccessible() {
        DtoEntityMappingAnalyzer.DtoEntityMappingFinding f =
                new DtoEntityMappingAnalyzer.DtoEntityMappingFinding("R", "High", "f", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("f", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r =
                new DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult(
                        java.util.List.of(f), 1,2,3,4,5,6,true,false);
        assertEquals(1, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mapperClassCount());
        assertEquals(2, r.modelMapperClassCount());
        assertEquals(3, r.entityClassCount());
        assertEquals(4, r.dtoClassCount());
        assertEquals(5, r.manualMappingClassCount());
        assertEquals(6, r.circularRefClassCount());
        assertTrue(r.hasMapStruct());
        assertFalse(r.hasModelMapper());
        assertFalse(r.hasCritical());
        assertTrue(r.hasHigh());
        assertNotNull(r.toSummary());
    }

    @Test
    void ignoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@Entity DTO Mapper ModelMapper setA(b.getC()); @JsonManagedReference");
        Files.writeString(root.resolve("src/script.js"), "@Entity class UserDTO {}");
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r = new DtoEntityMappingAnalyzer().analyze(root);
        assertEquals(0, r.mapperClassCount());
        assertEquals(0, r.modelMapperClassCount());
        assertEquals(0, r.entityClassCount());
        assertEquals(0, r.dtoClassCount());
        assertEquals(0, r.manualMappingClassCount());
        assertEquals(0, r.circularRefClassCount());
        assertFalse(r.hasMapStruct());
        assertFalse(r.hasModelMapper());
        assertEquals(0, r.totalFindings());
    }

    @Test
    void missingMapperConfigBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "class A { @Entity void x(){} }");
        Files.writeString(src.resolve("B.java"), "class UserDTO {}");
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r = new DtoEntityMappingAnalyzer().analyze(root);
        assertEquals(1, r.entityClassCount());
        assertEquals(1, r.dtoClassCount());
        assertFalse(r.hasMapStruct());
        assertFalse(r.hasModelMapper());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_MAPPER_CONFIG".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("A.java"), "class A { @Entity void x(){} }");
        Files.writeString(src2.resolve("B.java"), "class UserDTO {}");
        Files.writeString(src2.resolve("M.java"), "@Mapper interface M{}");
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r2 = new DtoEntityMappingAnalyzer().analyze(src2);
        assertTrue(r2.hasMapStruct());
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_MAPPER_CONFIG".equals(f.ruleId())));

        Path src3 = root.resolve("src3");
        Files.createDirectories(src3);
        Files.writeString(src3.resolve("A.java"), "class A { @Entity void x(){} }");
        Files.writeString(src3.resolve("B.java"), "class UserDTO {}");
        Files.writeString(src3.resolve("M.java"), "class C { ModelMapper m; }");
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r3 = new DtoEntityMappingAnalyzer().analyze(src3);
        assertTrue(r3.hasModelMapper());
        assertTrue(r3.findings().stream().noneMatch(f -> "MISSING_MAPPER_CONFIG".equals(f.ruleId())));
    }

    @Test
    void entityExposedDirectlyBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("E.java"), "class E { @Entity void x(){} }");
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r = new DtoEntityMappingAnalyzer().analyze(root);
        assertEquals(1, r.entityClassCount());
        assertEquals(0, r.dtoClassCount());
        assertTrue(r.findings().stream().anyMatch(f -> "ENTITY_EXPOSED_DIRECTLY".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("E.java"), "class E { @Entity void x(){} }");
        Files.writeString(src2.resolve("D.java"), "class EDTO {}");
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r2 = new DtoEntityMappingAnalyzer().analyze(src2);
        assertTrue(r2.findings().stream().noneMatch(f -> "ENTITY_EXPOSED_DIRECTLY".equals(f.ruleId())));
    }

    @Test
    void detectsManualMappingAndCircularRefs(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("M.java"), "class M { void m(A a,B b){ b.setName(a.getName()); } }");
        Files.writeString(src.resolve("C.java"), "class C { @JsonBackReference Object x; }");
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r = new DtoEntityMappingAnalyzer().analyze(root);
        assertEquals(1, r.manualMappingClassCount());
        assertEquals(1, r.circularRefClassCount());
        assertTrue(r.findings().stream().anyMatch(f -> "MANUAL_FIELD_MAPPING".equals(f.ruleId()) && "Medium".equals(f.severity())));
    }

    @Test
    void findingAndResultAccessors() {
        DtoEntityMappingAnalyzer.DtoEntityMappingFinding f = new DtoEntityMappingAnalyzer.DtoEntityMappingFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        DtoEntityMappingAnalyzer.DtoEntityMappingFinding crit = new DtoEntityMappingAnalyzer.DtoEntityMappingFinding("C","Critical","fp","d","rec");
        DtoEntityMappingAnalyzer.DtoEntityMappingFinding med = new DtoEntityMappingAnalyzer.DtoEntityMappingFinding("M","Medium","fp","d","rec");
        DtoEntityMappingAnalyzer.DtoEntityMappingFinding low = new DtoEntityMappingAnalyzer.DtoEntityMappingFinding("L","Low","fp","d","rec");
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult r = new DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult(
                java.util.List.of(f, crit, med, low), 1,2,3,4,5,6,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.mapperClassCount());
        assertEquals(2, r.modelMapperClassCount());
        assertEquals(3, r.entityClassCount());
        assertEquals(4, r.dtoClassCount());
        assertEquals(5, r.manualMappingClassCount());
        assertEquals(6, r.circularRefClassCount());
        assertTrue(r.hasMapStruct());
        assertTrue(r.hasModelMapper());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult empty = new DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,0,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }
}
