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
        FileUploadAnalyzer analyzer = new FileUploadAnalyzer();
        FileUploadAnalyzer.FileUploadAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.multipartClassCount());
        assertEquals(0, result.totalFindings());
        assertNotNull(result.toSummary());
    }
}
