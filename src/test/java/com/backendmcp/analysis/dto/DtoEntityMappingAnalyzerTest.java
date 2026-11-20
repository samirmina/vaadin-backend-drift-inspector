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
}
