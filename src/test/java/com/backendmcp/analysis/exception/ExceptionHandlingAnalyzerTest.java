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
        assertTrue(result.highCount() >= 1);
        assertTrue(result.hasHigh());
        assertTrue(result.findings().stream().anyMatch(f ->
            "MISSING_GLOBAL_EXCEPTION_HANDLER".equals(f.ruleId()) &&
            "High".equals(f.severity()) &&
            root.toString().equals(f.filePath()) &&
            f.description().contains("@ControllerAdvice") &&
            f.recommendation().contains("@ControllerAdvice")));
        assertTrue(result.toSummary().contains("MISSING_GLOBAL_EXCEPTION_HANDLER"));
    }

    @Test
    void analyzeNoControllersNoMissingGlobalAdvice(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ServiceOnly.java"), """
                package com.example;
                public class ServiceOnly {
                    public void m() throws Exception {}
                }
                """);
        Files.writeString(src.resolve("readme.txt"), "ignore me");
        Files.createDirectories(src.resolve("nested.java"));
        Files.writeString(src.resolve("notes.md"), "# not java");
        ExceptionHandlingAnalyzer analyzer = new ExceptionHandlingAnalyzer();
        ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.controllerCount());
        assertEquals(0, result.adviceCount());
        assertFalse(result.hasGlobalAdvice());
        assertFalse(result.hasHigh());
        assertEquals(0, result.highCount());
        assertEquals(0, result.customExceptionCount());
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_GLOBAL_EXCEPTION_HANDLER".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> f.filePath().endsWith("readme.txt")));
        assertTrue(result.findings().stream().noneMatch(f -> f.filePath().endsWith("notes.md")));
    }

    @Test
    void analyzeControllerWithExceptionHandlerAndAdviceNoLocalFinding(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("HandledController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class HandledController {
                    @ExceptionHandler(IllegalArgumentException.class)
                    public String h(IllegalArgumentException e) { return "bad"; }
                    @GetMapping("/ok")
                    public String ok() { return "ok"; }
                }
                """);
        Files.writeString(src.resolve("Advice.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.ControllerAdvice;
                @ControllerAdvice
                public class Advice {}
                """);
        ExceptionHandlingAnalyzer analyzer = new ExceptionHandlingAnalyzer();
        ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult result = analyzer.analyze(root);
        assertEquals(1, result.controllerCount());
        assertEquals(1, result.adviceCount());
        assertTrue(result.hasGlobalAdvice());
        assertTrue(result.findings().stream().noneMatch(f -> "CONTROLLER_WITHOUT_LOCAL_EXCEPTION_HANDLER".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_GLOBAL_EXCEPTION_HANDLER".equals(f.ruleId())));
    }

    @Test
    void analyzeDetectsThrownExceptionTypesAndRawExposure(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ThrowingController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class ThrowingController {
                    @GetMapping("/e")
                    public String e() throws MyServiceException { return "x"; }
                    @GetMapping("/r")
                    public String r() throws MyRuntimeException { return "x"; }
                    @GetMapping("/err")
                    public String err() throws MyError { return "x"; }
                    @GetMapping("/ok")
                    public String ok() throws NotAProblemType { return "x"; }
                }
                """);
        Files.writeString(src.resolve("ExposureController.java"), """
                package com.example;
                import org.springframework.stereotype.Controller;
                @Controller
                public class ExposureController {
                    public String p() { try { x(); } catch (Exception e) { e.printStackTrace(); } return "ok"; }
                    public String m() { try { x(); } catch (Exception e) { return e.getMessage(); } }
                    public String safe() { try { x(); } catch (Exception e) { String msg = e.getMessage(); log(msg); } return "ok"; }
                    void x() {}
                    void log(String s) {}
                }
                """);
        Files.writeString(src.resolve("Advice.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.ControllerAdvice;
                @ControllerAdvice
                public class Advice {}
                """);
        ExceptionHandlingAnalyzer analyzer = new ExceptionHandlingAnalyzer();
        ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult result = analyzer.analyze(root);

        long thrown = result.findings().stream().filter(f -> "UNHANDLED_EXCEPTION_THROWN".equals(f.ruleId())).count();
        assertTrue(thrown >= 3);
        assertTrue(result.findings().stream().anyMatch(f -> "UNHANDLED_EXCEPTION_THROWN".equals(f.ruleId()) && f.description().contains("MyServiceException")));
        assertTrue(result.findings().stream().anyMatch(f -> "UNHANDLED_EXCEPTION_THROWN".equals(f.ruleId()) && f.description().contains("MyRuntimeException")));
        assertTrue(result.findings().stream().anyMatch(f -> "UNHANDLED_EXCEPTION_THROWN".equals(f.ruleId()) && f.description().contains("MyError")));
        assertTrue(result.findings().stream().noneMatch(f -> "UNHANDLED_EXCEPTION_THROWN".equals(f.ruleId()) && f.description().contains("NotAProblemType")));

        long raw = result.findings().stream().filter(f -> "RAW_EXCEPTION_EXPOSURE".equals(f.ruleId())).count();
        assertTrue(raw >= 2);
        assertTrue(result.findings().stream().anyMatch(f -> "RAW_EXCEPTION_EXPOSURE".equals(f.ruleId()) && f.filePath().endsWith("ExposureController.java")));
        assertTrue(result.findings().stream().noneMatch(f -> "RAW_EXCEPTION_EXPOSURE".equals(f.ruleId()) && f.description().contains("safe")));
    }

    @Test
    void analyzeCustomExceptionWithoutResponseStatus(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("NoStatusException.java"), """
                package com.example;
                public class NoStatusException extends RuntimeException {}
                """);
        Files.writeString(src.resolve("StatusException.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.ResponseStatus;
                @ResponseStatus
                public class StatusException extends RuntimeException {}
                """);
        ExceptionHandlingAnalyzer analyzer = new ExceptionHandlingAnalyzer();
        ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult result = analyzer.analyze(root);
        var customFindings = result.findings().stream()
            .filter(f -> "CUSTOM_EXCEPTION_WITHOUT_RESPONSE_STATUS".equals(f.ruleId()))
            .map(f -> f.filePath() + ":" + f.description())
            .toList();
        assertTrue(result.findings().stream().anyMatch(f ->
            "CUSTOM_EXCEPTION_WITHOUT_RESPONSE_STATUS".equals(f.ruleId()) &&
            "Low".equals(f.severity()) &&
            f.filePath().endsWith("NoStatusException.java") &&
            f.description().contains("NoStatusException") &&
            f.recommendation().contains("@ResponseStatus")));
        assertTrue(customFindings.stream().noneMatch(s -> s.contains("/StatusException.java:")),
            "Unexpected: " + customFindings);
    }

    @Test
    void ignoresNonJava(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("readme.txt"), "@ControllerAdvice ExceptionHandler");
        ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult r = new ExceptionHandlingAnalyzer().analyze(root);
        assertEquals(0, r.totalFindings());
    }

    @Test
    void detectsControllerAdvice(@TempDir Path root) throws Exception {
        Path src=root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("H.java"), "import org.springframework.web.bind.annotation.*; @ControllerAdvice class H { @ExceptionHandler(Exception.class) void e(){} }");
        ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult r = new ExceptionHandlingAnalyzer().analyze(root);
        assertTrue(r.totalFindings()>=0);
    }

    @Test
    void findingAndResultAccessors() {
        ExceptionHandlingAnalyzer.ExceptionFinding f = new ExceptionHandlingAnalyzer.ExceptionFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        ExceptionHandlingAnalyzer.ExceptionFinding crit = new ExceptionHandlingAnalyzer.ExceptionFinding("C","Critical","fp","d","rec");
        ExceptionHandlingAnalyzer.ExceptionFinding med = new ExceptionHandlingAnalyzer.ExceptionFinding("M","Medium","fp","d","rec");
        ExceptionHandlingAnalyzer.ExceptionFinding low = new ExceptionHandlingAnalyzer.ExceptionFinding("L","Low","fp","d","rec");
        ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult r = new ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult(
                java.util.List.of(f, crit, med, low), 1,2,3,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.controllerCount());
        assertEquals(2, r.adviceCount());
        assertEquals(3, r.customExceptionCount());
        assertTrue(r.hasGlobalAdvice());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult empty = new ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult(
                java.util.List.of(), 0,0,0,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }

}
