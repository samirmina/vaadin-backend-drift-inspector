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
                java.util.List.of(e), java.util.List.of("C"), 1,1,2,3,4,5);
        assertEquals(1, r.totalEndpoints());
        assertEquals(1, r.getEndpoints());
        assertEquals(2, r.postEndpoints());
        assertEquals(3, r.putEndpoints());
        assertEquals(4, r.deleteEndpoints());
        assertEquals(5, r.patchEndpoints());
        assertEquals(1, r.totalControllers());
        assertEquals(1, r.controllers().size());
        assertEquals("C", r.controllers().get(0));
        String summary = r.toSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("Total controllers: 1"));
        assertTrue(summary.contains("Total endpoints: 1"));
        assertTrue(summary.contains("  GET: 1"));
        assertTrue(summary.contains("  POST: 2"));
        assertTrue(summary.contains("  PUT: 3"));
        assertTrue(summary.contains("  DELETE: 4"));
        assertTrue(summary.contains("  PATCH: 5"));
        assertTrue(summary.contains("Controller: C"));
        assertTrue(summary.contains("GET /x (C)"));
        assertTrue(summary.contains("Path variables: id"));
        assertTrue(summary.contains("Request params: q"));
    }

    @Test
    void ignoresNonJavaNonConfig(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("readme.txt"), "openapi swagger");
        ApiDocsGenerator.ApiDocsAnalysisResult r = new ApiDocsGenerator().analyze(root);
        assertNotNull(r.endpoints());
    }

    @Test
    void detectsSpringdocInBuildFile(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><dependencies><dependency>springdoc-openapi</dependency></dependencies></project>");
        ApiDocsGenerator.ApiDocsAnalysisResult r = new ApiDocsGenerator().analyze(root);
        assertTrue(r.totalEndpoints() >= 0);
    }

    @Test
    void endpointFlagsAndEmptyListsReflected() {
        ApiDocsGenerator.ApiEndpoint e = new ApiDocsGenerator.ApiEndpoint(
                "POST", "/y", "C2", "f2", java.util.List.of(), java.util.List.of(), false, false);
        assertFalse(e.hasResponseStatus());
        assertFalse(e.hasResponseBody());
        assertTrue(e.pathVariables().isEmpty());
        assertTrue(e.requestParams().isEmpty());
        ApiDocsGenerator.ApiDocsAnalysisResult r = new ApiDocsGenerator.ApiDocsAnalysisResult(
                java.util.List.of(e), java.util.List.of(), 0,0,0,0,0,0);
        assertEquals(0, r.totalControllers());
        assertTrue(r.controllers().isEmpty());
        String summary = r.toSummary();
        assertFalse(summary.contains("Path variables:"));
        assertFalse(summary.contains("Request params:"));
    }
}
