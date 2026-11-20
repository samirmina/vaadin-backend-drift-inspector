package com.backendmcp.analysis.docs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ApiDocsGeneratorTest {

    @Test
    void emptyProject_producesResult(@TempDir Path root) {
        ApiDocsGenerator analyzer = new ApiDocsGenerator();
        ApiDocsGenerator.ApiDocsAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.totalControllers());
        assertEquals(0, r.totalEndpoints());
        assertNotNull(r.endpoints());
        assertNotNull(r.controllers());
        assertNotNull(r.toSummary());
        assertTrue(r.toSummary().contains("API Documentation"));
    }

    @Test
    void detectsControllersAndEndpoints(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UserController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RequestMapping("/api/users")
                @RestController
                class UserController {
                    @GetMapping("/{id}")
                    public String get(@PathVariable String id, @RequestParam("verbose") String v){ return ""; }
                    @PostMapping("/items")
                    @ResponseStatus(code = org.springframework.http.HttpStatus.CREATED)
                    public String create(@RequestBody String body){ return ""; }
                    @PutMapping("/{id}")
                    public String update(@PathVariable String id){ return ""; }
                    @DeleteMapping("/{id}")
                    public void delete(@PathVariable String id){}
                    @PatchMapping("/{id}")
                    public String patch(@PathVariable String id){ return ""; }
                }
                """);

        ApiDocsGenerator analyzer = new ApiDocsGenerator();
        ApiDocsGenerator.ApiDocsAnalysisResult r = analyzer.analyze(root);

        assertNotNull(r);
        assertNotNull(r.endpoints());
        assertNotNull(r.controllers());
        assertTrue(r.totalControllers() >= 1);
        assertTrue(r.totalEndpoints() >= 1);
        assertTrue(r.getEndpoints() + r.postEndpoints() + r.putEndpoints() + r.deleteEndpoints() + r.patchEndpoints() >= 1);
        assertFalse(r.endpoints().isEmpty());
        for (ApiDocsGenerator.ApiEndpoint e : r.endpoints()) {
            assertNotNull(e.httpMethod());
            assertNotNull(e.path());
            assertNotNull(e.controller());
            assertNotNull(e.filePath());
            assertNotNull(e.pathVariables());
            assertNotNull(e.requestParams());
        }
        String summary = r.toSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("API Documentation"));
        assertTrue(summary.contains("Total endpoints"));
    }

    @Test
    void endpointAndResultRecordsAccessible() {
        ApiDocsGenerator.ApiEndpoint e = new ApiDocsGenerator.ApiEndpoint(
                "GET", "/x", "C", "f", java.util.List.of("id"), java.util.List.of("q"), true, true);
        assertEquals("GET", e.httpMethod());
        assertEquals("/x", e.path());
        assertEquals("C", e.controller());
        assertEquals("f", e.filePath());
        assertEquals(1, e.pathVariables().size());
        assertEquals(1, e.requestParams().size());
        assertTrue(e.hasResponseStatus());
        assertTrue(e.hasResponseBody());
        ApiDocsGenerator.ApiDocsAnalysisResult r = new ApiDocsGenerator.ApiDocsAnalysisResult(
                java.util.List.of(e), java.util.List.of("C"), 1,1,0,0,0,0);
        assertEquals(1, r.totalEndpoints());
        assertEquals(1, r.getEndpoints());
        assertEquals(1, r.totalControllers());
        assertNotNull(r.toSummary());
    }
}
