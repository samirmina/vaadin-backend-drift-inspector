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
        assertTrue(result.controllerCount() >= 1);
        assertTrue(result.responseEntityCount() >= 1);
        assertTrue(result.responseBodyCount() >= 1);
        assertTrue(result.rawExceptionClassCount() >= 1);
        assertFalse(result.hasGlobalExceptionHandler());
        assertFalse(result.hasProblemDetail());
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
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
        assertNotNull(result.toSummary());
    }
}
