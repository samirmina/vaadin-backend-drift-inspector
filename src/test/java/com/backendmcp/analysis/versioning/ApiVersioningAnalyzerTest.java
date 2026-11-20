package com.backendmcp.analysis.versioning;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ApiVersioningAnalyzerTest {

    @Test
    void analyzeControllersWithoutVersioning(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UserController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                @RequestMapping("/users")
                public class UserController {
                    @GetMapping public String list(){ return "ok"; }
                }
                """);

        ApiVersioningAnalyzer analyzer = new ApiVersioningAnalyzer();
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.controllerCount() >= 1);
        assertTrue(result.controllersWithoutVersionCount() >= 1);
        assertFalse(result.hasVersionInPath());
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
    }

    @Test
    void analyzeWithPathVersioningAndDeprecated(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("V1Controller.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                @RequestMapping("/api/v1/users")
                public class V1Controller {
                    @Deprecated
                    @GetMapping public String list(){ return "ok"; }
                }
                """);
        Files.writeString(src.resolve("V2Controller.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                @RequestMapping("/api/v2/users")
                public class V2Controller {
                    @GetMapping public String list(){ return "ok"; }
                }
                """);

        ApiVersioningAnalyzer analyzer = new ApiVersioningAnalyzer();
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult result = analyzer.analyze(root);

        assertTrue(result.hasVersionInPath());
        assertTrue(result.controllersWithVersionCount() >= 1);
        assertTrue(result.deprecatedEndpointCount() >= 1);
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeMixedVersioningStrategies(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("MixedController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                @RequestMapping("/api/v1/mixed")
                public class MixedController {
                    @GetMapping
                    public String get(@RequestParam String version, @RequestHeader("api-version") String hv){ return "ok"; }
                }
                """);

        ApiVersioningAnalyzer analyzer = new ApiVersioningAnalyzer();
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.hasVersionInPath() || result.hasVersionParam() || result.hasVersionHeader());
        assertNotNull(result.toSummary());
    }
}
