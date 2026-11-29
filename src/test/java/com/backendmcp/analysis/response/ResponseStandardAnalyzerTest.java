package com.backendmcp.analysis.response;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ResponseStandardAnalyzerTest {

    @Test
    void analyzeDetectsMissingStandardsAndRawExceptions(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ApiController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.http.ResponseEntity;
                @RestController
                public class ApiController {
                    @GetMapping("/x")
                    @ResponseBody
                    public ResponseEntity<String> x() {
                        try { return ResponseEntity.ok("x"); }
                        catch(Exception e){ return ResponseEntity.badRequest().body(e.getMessage()); }
                    }
                }
                """);

        ResponseStandardAnalyzer analyzer = new ResponseStandardAnalyzer();
        ResponseStandardAnalyzer.ResponseStandardAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertEquals(1, result.controllerCount());
        assertEquals(1, result.responseEntityCount());
        assertEquals(1, result.responseBodyCount());
        assertEquals(0, result.responseStatusCount());
        assertEquals(1, result.rawExceptionClassCount());
        assertFalse(result.hasGlobalExceptionHandler());
        assertFalse(result.hasProblemDetail());
        assertEquals(4, result.totalFindings());
        assertEquals(0, result.criticalCount());
        assertEquals(1, result.highCount());
        assertEquals(3, result.mediumCount());
        assertEquals(0, result.lowCount());
        assertFalse(result.hasCritical());
        assertTrue(result.hasHigh());
        assertTrue(result.findings().stream().anyMatch(f -> "RAW_EXCEPTION_MESSAGE".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_PROBLEM_DETAIL".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_GLOBAL_EXCEPTION_HANDLER".equals(f.ruleId()) && "High".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "RAW_EXCEPTION_EXPOSED".equals(f.ruleId()) && f.description().contains("1 file(s)")));
        String summary = result.toSummary();
        assertTrue(summary.contains("Controllers: 1"));
        assertTrue(summary.contains("Classes with ResponseEntity: 1"));
        assertTrue(summary.contains("Classes with @ResponseBody: 1"));
        assertTrue(summary.contains("Classes with raw exception exposure: 1"));
        assertTrue(summary.contains("Has Problem Detail format: false"));
        assertTrue(summary.contains("Has global exception handler: false"));
        assertTrue(summary.contains("Total findings: 4"));
        assertTrue(summary.contains("  High: 1"));
        assertTrue(summary.contains("  Medium: 3"));
    }

    @Test
    void analyzeWithProblemDetailAndAdvice(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("GlobalHandler.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.http.ProblemDetail;
                @RestControllerAdvice
                public class GlobalHandler {
                    @ExceptionHandler(Exception.class)
                    public ProblemDetail handle(Exception e){ return null; }
                }
                """);
        Files.writeString(src.resolve("ApiController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class ApiController {
                    @ResponseStatus(org.springframework.http.HttpStatus.OK)
                    @GetMapping("/ok") public String ok(){ return "ok"; }
                }
                """);

        ResponseStandardAnalyzer analyzer = new ResponseStandardAnalyzer();
        ResponseStandardAnalyzer.ResponseStandardAnalysisResult result = analyzer.analyze(root);

        assertTrue(result.hasGlobalExceptionHandler());
        assertTrue(result.hasProblemDetail());
        assertTrue(result.responseStatusCount() >= 1);
        assertEquals(0, result.rawExceptionClassCount());
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_PROBLEM_DETAIL".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_GLOBAL_EXCEPTION_HANDLER".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "RAW_EXCEPTION_MESSAGE".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "RAW_EXCEPTION_EXPOSED".equals(f.ruleId())));
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeNoControllersNoFindings(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Plain.java"), "package com.example; class Plain {}");
        Files.writeString(src.resolve("notes.txt"), "@RestController ProblemDetail");
        Files.createDirectories(src.resolve("Dir.java"));
        ResponseStandardAnalyzer analyzer = new ResponseStandardAnalyzer();
        ResponseStandardAnalyzer.ResponseStandardAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.controllerCount());
        assertFalse(result.hasGlobalExceptionHandler());
        assertFalse(result.hasProblemDetail());
        assertEquals(0, result.totalFindings());
        assertTrue(result.findings().isEmpty());
    }

    @Test
    void analyzeControllerMissingProblemDetailAndHandler(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("C.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class C { @GetMapping("/x") public String x(){ return "x"; } }
                """);
        ResponseStandardAnalyzer analyzer = new ResponseStandardAnalyzer();
        ResponseStandardAnalyzer.ResponseStandardAnalysisResult result = analyzer.analyze(root);
        assertEquals(1, result.controllerCount());
        assertFalse(result.hasProblemDetail());
        assertFalse(result.hasGlobalExceptionHandler());
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_PROBLEM_DETAIL".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_GLOBAL_EXCEPTION_HANDLER".equals(f.ruleId()) && "High".equals(f.severity())));
    }

    @Test
    void analyzeRawExceptionExposureReported(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("GlobalHandler.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.http.ProblemDetail;
                @RestControllerAdvice
                public class GlobalHandler { @ExceptionHandler(Exception.class) public ProblemDetail handle(Exception e){ return null; } }
                """);
        Files.writeString(src.resolve("BadController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class BadController {
                    @GetMapping("/x")
                    public String x(){ try { return "x"; } catch(Exception e){ return e.getMessage(); } }
                }
                """);
        ResponseStandardAnalyzer analyzer = new ResponseStandardAnalyzer();
        ResponseStandardAnalyzer.ResponseStandardAnalysisResult result = analyzer.analyze(root);
        assertEquals(1, result.rawExceptionClassCount());
        assertTrue(result.findings().stream().anyMatch(f -> "RAW_EXCEPTION_MESSAGE".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "RAW_EXCEPTION_EXPOSED".equals(f.ruleId()) && f.description().contains("1 file(s)")));
    }

    @Test
    void ignoresNonJava(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("readme.md"), "ResponseEntity ProblemDetail @ControllerAdvice");
        ResponseStandardAnalyzer.ResponseStandardAnalysisResult r = new ResponseStandardAnalyzer().analyze(root);
        assertNotNull(r.findings());
    }

    @Test
    void detectsControllerAndProblemDetail(@TempDir Path root) throws Exception {
        Path src=root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("C.java"), "import org.springframework.web.bind.annotation.*; @RestController class C { @GetMapping(\"/x\") ResponseEntity<String> x(){ return null; } } class P { ProblemDetail p; }");
        ResponseStandardAnalyzer.ResponseStandardAnalysisResult r = new ResponseStandardAnalyzer().analyze(root);
        assertTrue(r.controllerCount()>=1);
        assertTrue(r.hasProblemDetail());
    }

    @Test
    void findingAccessors() {
        ResponseStandardAnalyzer.ResponseStandardFinding f = new ResponseStandardAnalyzer.ResponseStandardFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
    }
}
