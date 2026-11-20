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
}
