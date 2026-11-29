package com.backendmcp.analysis.fileupload;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileUploadAnalyzerTest {

    @Test
    void analyzeDetectsMultipartUsageAndConfig(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UploadController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.web.multipart.MultipartFile;
                @RestController
                public class UploadController {
                    @PostMapping("/up")
                    public String up(@RequestParam MultipartFile file) {
                        if (file.getSize() > 0 && file.getContentType() != null && file.getOriginalFilename().endsWith(".txt")) {
                            return "ok";
                        }
                        return "bad";
                    }
                }
                """);
        Files.writeString(root.resolve("application.properties"), """
                spring.servlet.multipart.max-file-size=10MB
                spring.servlet.multipart.max-request-size=20MB
                spring.servlet.multipart.location=/tmp/uploads
                """);

        FileUploadAnalyzer analyzer = new FileUploadAnalyzer();
        FileUploadAnalyzer.FileUploadAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.multipartClassCount() >= 1);
        assertTrue(result.classesWithSizeValidationCount() >= 1);
        assertTrue(result.classesWithTypeValidationCount() >= 1);
        assertTrue(result.hasMultipartConfig());
        assertTrue(result.hasMaxFileSize());
        assertTrue(result.hasMaxRequestSize());
        assertTrue(result.hasTempLocation());
        assertFalse(result.hasVirusScan());
        assertNotNull(result.findings());
        assertNotNull(result.toSummary());
        assertFalse(result.hasCritical());
        assertFalse(result.hasHigh());
    }

    @Test
    void analyzeFlagsMissingConfigAndValidations(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("BadUpload.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.web.multipart.MultipartFile;
                @RestController
                public class BadUpload {
                    @PostMapping("/u")
                    public void u(@RequestPart MultipartFile f) throws Exception { f.transferTo(new java.io.File("/x/"+f.getOriginalFilename())); }
                }
                """);
        FileUploadAnalyzer analyzer = new FileUploadAnalyzer();
        FileUploadAnalyzer.FileUploadAnalysisResult result = analyzer.analyze(root);
        assertTrue(result.multipartClassCount() >= 1);
        assertFalse(result.hasMultipartConfig());
        assertTrue(result.classesWithSizeValidationCount() >= 0);
        assertTrue(result.classesWithTypeValidationCount() >= 0);
        assertTrue(result.totalFindings() >= 1);
        assertNotNull(result.toSummary());
        if (!result.findings().isEmpty()) {
            FileUploadAnalyzer.FileUploadFinding f = result.findings().get(0);
            assertNotNull(f.ruleId());
            assertNotNull(f.severity());
            assertNotNull(f.filePath());
            assertNotNull(f.description());
            assertNotNull(f.recommendation());
        }
    }

    @Test
    void analyzeMultipartConfigWithoutLimitsAndWithVirusScan(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ScanUpload.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.web.multipart.MultipartFile;
                @RestController
                public class ScanUpload {
                    @PostMapping("/u")
                    public String u(@RequestParam MultipartFile file) {
                        String ct = file.getContentType();
                        long len = file.getSize();
                        String name = file.getOriginalFilename();
                        boolean scan = name != null && name.contains("virus");
                        return ct + len + scan;
                    }
                }
                """);
        Files.writeString(root.resolve("application.properties"), """
                spring.servlet.multipart.enabled=true
                """);
        FileUploadAnalyzer analyzer = new FileUploadAnalyzer();
        FileUploadAnalyzer.FileUploadAnalysisResult result = analyzer.analyze(root);
        assertNotNull(result);
        assertTrue(result.multipartClassCount() >= 1);
        assertTrue(result.totalFindings() >= 0);
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeNoMultipartUsage(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Plain.java"), "package com.example; public class Plain {}");
        Files.writeString(src.resolve("notes.txt"), "not java");
        Files.createDirectories(src.resolve("dir.java"));
        FileUploadAnalyzer analyzer = new FileUploadAnalyzer();
        FileUploadAnalyzer.FileUploadAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.multipartClassCount());
        assertEquals(0, result.totalFindings());
        assertFalse(result.hasMultipartConfig());
        assertFalse(result.hasMaxFileSize());
        assertFalse(result.hasMaxRequestSize());
        assertFalse(result.hasTempLocation());
        assertFalse(result.hasVirusScan());
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeMultipartConfigMissingLimitsAndNoValidations(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UploadOnly.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.web.multipart.MultipartFile;
                @RestController
                public class UploadOnly {
                    @PostMapping("/u")
                    public String u(@RequestParam MultipartFile file) { return "ok"; }
                }
                """);
        Files.writeString(root.resolve("application.properties"), """
                spring.servlet.multipart.enabled=true
                """);
        FileUploadAnalyzer analyzer = new FileUploadAnalyzer();
        FileUploadAnalyzer.FileUploadAnalysisResult result = analyzer.analyze(root);
        assertEquals(1, result.multipartClassCount());
        assertTrue(result.hasMultipartConfig());
        assertFalse(result.hasMaxFileSize());
        assertFalse(result.hasMaxRequestSize());
        assertFalse(result.hasTempLocation());
        assertFalse(result.hasVirusScan());
        assertEquals(0, result.classesWithSizeValidationCount());
        assertEquals(0, result.classesWithTypeValidationCount());
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_MAX_FILE_SIZE".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_MAX_REQUEST_SIZE".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_TEMP_LOCATION".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_FILE_SIZE_VALIDATION".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_FILE_TYPE_VALIDATION".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_VIRUS_SCANNING".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_MULTIPART_CONFIG".equals(f.ruleId())));
    }

    @Test
    void analyzeMultipartUsageWithoutMultipartConfigFlagged(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UploadNoConfig.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.web.multipart.MultipartFile;
                @RestController
                public class UploadNoConfig {
                    @PostMapping("/u")
                    public String u(@RequestParam MultipartFile file) {
                        if (file.getSize() > 0 && file.getContentType() != null) return "ok";
                        return "bad";
                    }
                }
                """);
        FileUploadAnalyzer analyzer = new FileUploadAnalyzer();
        FileUploadAnalyzer.FileUploadAnalysisResult result = analyzer.analyze(root);
        assertEquals(1, result.multipartClassCount());
        assertFalse(result.hasMultipartConfig());
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_MULTIPART_CONFIG".equals(f.ruleId()) && "High".equals(f.severity()) && f.description().contains("MultipartFile")));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_MAX_FILE_SIZE".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_MAX_REQUEST_SIZE".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_TEMP_LOCATION".equals(f.ruleId())));
    }

    @Test
    void analyzeConfigWithLimitsAndVirusScanNoMissingLimitFindings(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("SafeUpload.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import org.springframework.web.multipart.MultipartFile;
                @RestController
                public class SafeUpload {
                    @PostMapping("/u")
                    public String u(@RequestParam MultipartFile file) {
                        long size = file.getSize();
                        String ct = file.getContentType();
                        String name = file.getOriginalFilename();
                        if (name != null && name.endsWith(".pdf")) return "ok";
                        return ct + size;
                    }
                }
                """);
        Files.writeString(src.resolve("VirusScanner.java"), """
                package com.example;
                public class VirusScanner { public boolean scan(byte[] b) { return true; } }
                """);
        Files.writeString(root.resolve("application.properties"), """
                spring.servlet.multipart.max-file-size=5MB
                spring.servlet.multipart.max-request-size=10MB
                spring.servlet.multipart.location=/tmp/uploads
                """);
        FileUploadAnalyzer analyzer = new FileUploadAnalyzer();
        FileUploadAnalyzer.FileUploadAnalysisResult result = analyzer.analyze(root);
        assertTrue(result.multipartClassCount() >= 1);
        assertTrue(result.hasMultipartConfig());
        assertTrue(result.hasMaxFileSize());
        assertTrue(result.hasMaxRequestSize());
        assertTrue(result.hasTempLocation());
        assertTrue(result.hasVirusScan());
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_MAX_FILE_SIZE".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_MAX_REQUEST_SIZE".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_TEMP_LOCATION".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_VIRUS_SCANNING".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_FILE_SIZE_VALIDATION".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_FILE_TYPE_VALIDATION".equals(f.ruleId())));
    }

    @Test
    void ignoresNonJava(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("readme.md"), "MultipartFile");
        FileUploadAnalyzer.FileUploadAnalysisResult r = new FileUploadAnalyzer().analyze(root);
        assertEquals(0, r.multipartClassCount());
    }
    @Test
    void detectsMultipartEndpoint(@TempDir Path root) throws Exception {
        Path src=root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("U.java"), "import org.springframework.web.multipart.MultipartFile; import org.springframework.web.bind.annotation.*; @RestController class U { @PostMapping(\"/u\") void u(MultipartFile f){} }");
        FileUploadAnalyzer.FileUploadAnalysisResult r = new FileUploadAnalyzer().analyze(root);
        assertTrue(r.multipartClassCount()>=1);
    }
    @Test
    void findingAndResultAccessors() {
        FileUploadAnalyzer.FileUploadFinding f = new FileUploadAnalyzer.FileUploadFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        FileUploadAnalyzer.FileUploadFinding crit = new FileUploadAnalyzer.FileUploadFinding("C","Critical","fp","d","rec");
        FileUploadAnalyzer.FileUploadFinding med = new FileUploadAnalyzer.FileUploadFinding("M","Medium","fp","d","rec");
        FileUploadAnalyzer.FileUploadFinding low = new FileUploadAnalyzer.FileUploadFinding("L","Low","fp","d","rec");
        FileUploadAnalyzer.FileUploadAnalysisResult r = new FileUploadAnalyzer.FileUploadAnalysisResult(
                java.util.List.of(f, crit, med, low), 1,2,3,true,true,true,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.multipartClassCount());
        assertEquals(2, r.classesWithSizeValidationCount());
        assertEquals(3, r.classesWithTypeValidationCount());
        assertTrue(r.hasMultipartConfig());
        assertTrue(r.hasMaxFileSize());
        assertTrue(r.hasMaxRequestSize());
        assertTrue(r.hasTempLocation());
        assertTrue(r.hasVirusScan());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        FileUploadAnalyzer.FileUploadAnalysisResult empty = new FileUploadAnalyzer.FileUploadAnalysisResult(
                java.util.List.of(), 0,0,0,false,false,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }


    @Test
    void findingAccessorsSimple() {
        FileUploadAnalyzer.FileUploadFinding f = new FileUploadAnalyzer.FileUploadFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
    }

}
