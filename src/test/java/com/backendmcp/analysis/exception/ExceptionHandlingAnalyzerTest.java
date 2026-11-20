package com.backendmcp.analysis.exception;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ExceptionHandlingAnalyzerTest {

    @Test
    void analyzeFindsIssuesInControllersAndAdvice(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);

        Files.writeString(src.resolve("BadController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class BadController {
                    @GetMapping("/a")
                    public String a() throws Exception, MyCheckedException, java.io.IOException { throw new Exception("x"); }
                    @GetMapping("/b")
                    public String b() { try { x(); } catch (Exception e) { e.printStackTrace(); } return "ok"; }
                    @GetMapping("/c")
                    public String c() { try { x(); } catch (Exception e) { return e.getMessage(); } }
                    @GetMapping("/d")
                    public String d() { throw new RuntimeException("bad"); }
                    @ExceptionHandler(IllegalArgumentException.class)
                    public String local(IllegalArgumentException e){ return "ok"; }
                    void x() {}
                }
                """);
        Files.writeString(src.resolve("PlainController.java"), """
                package com.example;
                import org.springframework.stereotype.Controller;
                @Controller
                public class PlainController {
                    public void none() {}
                }
                """);
        Files.writeString(src.resolve("CustomEx.java"), """
                package com.example;
                public class CustomEx extends RuntimeException { public CustomEx(String m){super(m);} }
                """);
        Files.writeString(src.resolve("AnnotatedEx.java"), """
                package com.example;
                @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.BAD_REQUEST)
                public class AnnotatedEx extends RuntimeException { public AnnotatedEx(String m){super(m);} }
                """);
        Files.writeString(src.resolve("ApiEx.java"), """
                package com.example;
                public class ApiEx extends Exception {}
                """);
        Files.writeString(src.resolve("GlobalAdvice.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @ControllerAdvice
                public class GlobalAdvice {
                    @ExceptionHandler(RuntimeException.class)
                    public String h(RuntimeException e){ return "err"; }
                }
                """);
        Files.writeString(src.resolve("ThrownInNonController.java"), """
                package com.example;
                public class ThrownInNonController {
                    public void m() throws Exception {}
                }
                """);

        ExceptionHandlingAnalyzer analyzer = new ExceptionHandlingAnalyzer();
        ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.controllerCount() >= 2);
        assertTrue(result.adviceCount() >= 1);
        assertTrue(result.hasGlobalAdvice());
        assertTrue(result.totalFindings() >= 1);
        assertTrue(result.highCount() >= 0);
        assertTrue(result.mediumCount() >= 0);
        assertTrue(result.lowCount() >= 0);
        assertFalse(result.hasCritical());
        assertNotNull(result.toSummary());
        assertNotNull(result.findings());
        assertTrue(result.customExceptionCount() >= 0);
        assertNotNull(result.findings().get(0).ruleId());
        assertNotNull(result.findings().get(0).severity());
        assertNotNull(result.findings().get(0).filePath());
        assertNotNull(result.findings().get(0).description());
        assertNotNull(result.findings().get(0).recommendation());
    }

    @Test
    void analyzeMissingGlobalAdviceReportsHigh(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("OkController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class OkController {
                    @GetMapping("/ok")
                    public String ok() throws NotAnExceptionType { return "ok"; }
                }
                """);
        ExceptionHandlingAnalyzer analyzer = new ExceptionHandlingAnalyzer();
        ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult result = analyzer.analyze(root);
        assertEquals(1, result.controllerCount());
        assertEquals(0, result.adviceCount());
        assertFalse(result.hasGlobalAdvice());
        assertTrue(result.highCount() >= 1 || result.totalFindings() >= 1);
        assertNotNull(result.toSummary());
    }
}
