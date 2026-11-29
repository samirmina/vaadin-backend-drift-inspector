package com.backendmcp.analysis.pagination;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PaginationSortingAnalyzerTest {

    @Test
    void analyzeControllersWithoutConfig(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UserController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class UserController {
                    @GetMapping("/users")
                    public String list() { return "ok"; }
                }
                """);
        Files.writeString(src.resolve("ItemController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.data.domain.Pageable;
                import org.springframework.data.domain.Sort;
                @RestController
                public class ItemController {
                    @GetMapping("/items")
                    public String list(Pageable pageable, Sort sort) { return "ok"; }
                }
                """);

        PaginationSortingAnalyzer analyzer = new PaginationSortingAnalyzer();
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.controllerCount() >= 2);
        assertTrue(result.controllersWithPageableCount() >= 1);
        assertTrue(result.controllersWithoutPageableCount() >= 1);
        assertTrue(result.controllersWithoutSortCount() >= 1);
        assertFalse(result.hasPageConfig());
        assertNotNull(result.findings());
        assertTrue(result.totalFindings() >= 0);
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeWithFullPageConfig(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), """
                spring.data.pageable.default-page-size=20
                spring.data.pageable.max-page-size=100
                spring.data.pageable.default-sort=id,desc
                """);
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("PagedController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.data.domain.Pageable;
                import org.springframework.data.domain.Sort;
                @RestController
                public class PagedController {
                    @GetMapping("/p")
                    public String list(Pageable p, Sort s){ return "ok"; }
                }
                """);

        PaginationSortingAnalyzer analyzer = new PaginationSortingAnalyzer();
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult result = analyzer.analyze(root);

        assertTrue(result.hasPageConfig());
        assertTrue(result.hasMaxPageSize());
        assertTrue(result.hasDefaultPageSize());
        assertTrue(result.hasDefaultSort());
        assertEquals(0, result.controllersWithoutPageableCount());
        assertEquals(0, result.controllersWithoutSortCount());
        assertNotNull(result.toSummary());
        assertTrue(result.criticalCount() >= 0);
        assertTrue(result.highCount() >= 0);
        assertTrue(result.mediumCount() >= 0);
        assertTrue(result.lowCount() >= 0);
    }

    @Test
    void analyzeNoControllersNoPageConfig(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ServiceOnly.java"), "package com.example; public class ServiceOnly {}");
        Files.writeString(src.resolve("notes.txt"), "ignore");
        Files.createDirectories(src.resolve("dir.java"));
        Files.writeString(root.resolve("application.properties"), "spring.data.pageable.default-page-size=20\nspring.data.pageable.max-page-size=100\n");
        Files.delete(root.resolve("application.properties"));
        // config file exists but not readable as properties target for pagination? no: just absent
        PaginationSortingAnalyzer analyzer = new PaginationSortingAnalyzer();
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.controllerCount());
        assertFalse(result.hasPageConfig());
        assertFalse(result.hasMaxPageSize());
        assertFalse(result.hasDefaultPageSize());
        assertFalse(result.hasDefaultSort());
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_PAGE_CONFIG".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "CONTROLLER_WITHOUT_PAGEABLE".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "CONTROLLER_WITHOUT_SORT".equals(f.ruleId())));
    }

    @Test
    void configFileNameBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("C.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.data.domain.Pageable;
                import org.springframework.data.domain.Sort;
                @RestController
                public class C { @GetMapping public String l(Pageable p, Sort s){return "";} }
                """);
        Files.writeString(root.resolve("application.yml"), """
                spring.data.pageable.default-page-size: 10
                spring.data.pageable.max-page-size: 50
                spring.data.pageable.default-sort: id
                """);
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult r = new PaginationSortingAnalyzer().analyze(root);
        assertTrue(r.hasPageConfig());
        assertTrue(r.hasMaxPageSize());
        assertTrue(r.hasDefaultPageSize());
        assertTrue(r.hasDefaultSort());

        Path root2 = root.resolve("r2");
        Files.createDirectories(root2.resolve("src"));
        Files.writeString(root2.resolve("src/C.java"), "@RestController class C { void l(Pageable p, Sort s){} }");
        Files.writeString(root2.resolve("application.yaml"), "spring.data.pageable.defaultPageSize: 10\nspring.data.pageable.maxPageSize: 50\nspring.data.pageable.defaultSort: id\n");
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult r2 = new PaginationSortingAnalyzer().analyze(root2);
        assertTrue(r2.hasPageConfig());
        assertTrue(r2.hasDefaultPageSize());
    }

    @Test
    void analyzePageConfigMissingLimitsAndDefaults(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), """
                spring.data.pageable.one-indexed-parameters=true
                """);
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("PagedController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.data.domain.Pageable;
                import org.springframework.data.domain.Sort;
                @RestController
                public class PagedController {
                    @GetMapping("/p")
                    public String list(Pageable p, Sort s){ return "ok"; }
                }
                """);
        PaginationSortingAnalyzer analyzer = new PaginationSortingAnalyzer();
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult result = analyzer.analyze(root);
        assertTrue(result.hasPageConfig());
        assertFalse(result.hasMaxPageSize());
        assertFalse(result.hasDefaultPageSize());
        assertFalse(result.hasDefaultSort());
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_MAX_PAGE_SIZE".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_DEFAULT_PAGE_SIZE".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_DEFAULT_SORT".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_PAGE_CONFIG".equals(f.ruleId())));
    }

    @Test
    void analyzeControllersMissingPageableAndSortReported(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), """
                spring.data.pageable.default-page-size=20
                spring.data.pageable.max-page-size=100
                spring.data.pageable.default-sort=id,desc
                """);
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("NoPageController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class NoPageController {
                    @GetMapping("/all")
                    public String all(){ return "ok"; }
                }
                """);
        Files.writeString(src.resolve("SortOnlyController.java"), """
                package com.example;
                import org.springframework.stereotype.Controller;
                import org.springframework.data.domain.Sort;
                @Controller
                public class SortOnlyController {
                    public String list(Sort sort){ return "ok"; }
                }
                """);
        PaginationSortingAnalyzer analyzer = new PaginationSortingAnalyzer();
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult result = analyzer.analyze(root);
        assertEquals(2, result.controllerCount());
        assertEquals(0, result.controllersWithPageableCount());
        assertEquals(2, result.controllersWithoutPageableCount());
        assertEquals(1, result.controllersWithoutSortCount());
        assertTrue(result.findings().stream().anyMatch(f -> "CONTROLLER_WITHOUT_PAGEABLE".equals(f.ruleId()) && f.description().contains("2 controller(s)")));
        assertTrue(result.findings().stream().anyMatch(f -> "CONTROLLER_WITHOUT_SORT".equals(f.ruleId()) && f.description().contains("1 controller(s)")));
    }
}
