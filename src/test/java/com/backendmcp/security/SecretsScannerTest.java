package com.backendmcp.security;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class SecretsScannerTest {

    @TempDir
    Path tempDir;

    @Test
    void scan_detectsAwsAccessKey() throws IOException {
        TargetProject project = createProjectWithFile("src/main/java/com/example/Config.java", """
            public class Config {
                String awsKey = "AKIAIOSFODNN7EXAMPLE";
            }
            """);

        SecretsScanner scanner = new SecretsScanner();
        SecretsScanner.ScanResult result = scanner.scan(project);

        assertThat(result.hasCritical()).isTrue();
        assertThat(result.findings()).anyMatch(f -> 
            f.patternName().equals("AWS Access Key ID") && 
            f.matchedText().equals("AKIAIOSFODNN7EXAMPLE")
        );
    }

    @Test
    void scan_detectsGitHubToken() throws IOException {
        TargetProject project = createProjectWithFile("src/main/resources/application.yml", """
            github:
              token: "ghp_abcdefghijklmnopqrstuvwxyz1234567890"
            """);

        SecretsScanner scanner = new SecretsScanner();
        SecretsScanner.ScanResult result = scanner.scan(project);

        assertThat(result.hasCritical()).isTrue();
        assertThat(result.findings()).anyMatch(f -> 
            f.patternName().equals("GitHub Personal Access Token")
        );
    }

    @Test
    void scan_detectsJdbcPassword() throws IOException {
        TargetProject project = createProjectWithFile("src/main/resources/application.properties", """
            spring.datasource.url=jdbc:postgresql://localhost:5432/mydb?user=admin&password=secret123
            """);

        SecretsScanner scanner = new SecretsScanner();
        SecretsScanner.ScanResult result = scanner.scan(project);

        assertThat(result.hasCritical()).isTrue();
        assertThat(result.findings()).anyMatch(f -> 
            f.patternName().equals("JDBC URL with Password")
        );
    }

    @Test
    void scan_detectsJwtToken() throws IOException {
        TargetProject project = createProjectWithFile("src/main/java/com/example/Auth.java", """
            public class Auth {
                String token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IkpvaG4gRG9lIiwiaWF0IjoxNTE2MjM5MDIyfQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c";
            }
            """);

        SecretsScanner scanner = new SecretsScanner();
        SecretsScanner.ScanResult result = scanner.scan(project);

        assertThat(result.hasHigh()).isTrue();
        assertThat(result.findings()).anyMatch(f -> 
            f.patternName().equals("JWT Token")
        );
    }

    @Test
    void scan_detectsPrivateKey() throws IOException {
        TargetProject project = createProjectWithFile("src/main/resources/private.key", """
            -----BEGIN RSA PRIVATE KEY-----
            MIIEowIBAAKCAQEA...
            -----END RSA PRIVATE KEY-----
            """);

        SecretsScanner scanner = new SecretsScanner();
        SecretsScanner.ScanResult result = scanner.scan(project);

        assertThat(result.hasCritical()).isTrue();
        assertThat(result.findings()).anyMatch(f -> 
            f.patternName().equals("RSA Private Key")
        );
    }

    @Test
    void scan_ignoresTestFiles() throws IOException {
        TargetProject project = createProjectWithFile("src/test/java/com/example/ConfigTest.java", """
            public class ConfigTest {
                String awsKey = "AKIAIOSFODNN7EXAMPLE"; // test key
            }
            """);

        SecretsScanner scanner = new SecretsScanner();
        SecretsScanner.ScanResult result = scanner.scan(project);

        // Should not detect because it's in a test file with "test" in path
        assertThat(result.findings().stream()
            .anyMatch(f -> f.patternName().equals("AWS Access Key ID")))
            .isFalse();
    }

    @Test
    void scan_ignoresComments() throws IOException {
        TargetProject project = createProjectWithFile("src/main/java/com/example/Config.java", """
            public class Config {
                // AWS Key: AKIAIOSFODNN7EXAMPLE (example only)
                String awsKey = "AKIAIOSFODNN7REALKEY";
            }
            """);

        SecretsScanner scanner = new SecretsScanner();
        SecretsScanner.ScanResult result = scanner.scan(project);

        // The commented example should be ignored, but real key should be found
        assertThat(result.findings().stream()
            .filter(f -> f.patternName().equals("AWS Access Key ID"))
            .count()).isEqualTo(1);
    }

    @Test
    void scan_ignoresPlaceholders() throws IOException {
        TargetProject project = createProjectWithFile("src/main/java/com/example/Config.java", """
            public class Config {
                String apiKey = "xxxxxxxxxxxxxxxxxxxx"; // placeholder
            }
            """);

        SecretsScanner scanner = new SecretsScanner();
        SecretsScanner.ScanResult result = scanner.scan(project);

        assertThat(result.findings().stream()
            .anyMatch(f -> f.patternName().equals("Generic API Key")))
            .isFalse();
    }

    @Test
    void scanSkipsUnreadableOrNonMatching(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("readme.txt"), "AKIAIOSFODNN7EXAMPLE");
        SecretsScanner.ScanResult r = new SecretsScanner().scan(new com.backendmcp.platform.TargetProject(root, com.backendmcp.platform.BuildSystem.MAVEN, "p", "1.0", java.util.List.of(), java.util.Map.of(), java.util.List.of()));
        assertNotNull(r);
    }

    @Test
    void scan_resultSummary_containsDetails() throws IOException {
        TargetProject project = createProjectWithFile("src/main/java/com/example/Config.java", """
            public class Config {
                String key = "AKIAIOSFODNN7EXAMPLE";
            }
            """);

        SecretsScanner scanner = new SecretsScanner();
        SecretsScanner.ScanResult result = scanner.scan(project);
        assertThat(result.totalCount()).isGreaterThan(0);
        assertThat(result.hasCritical()).isTrue();
        assertThat(result.hasHigh() || result.hasCritical()).isTrue();
        SecretsScanner.SecretFinding first = result.findings().get(0);
        assertThat(first.filePath()).contains("Config.java");
        assertThat(first.lineNumber()).isGreaterThan(0);
        assertThat(first.isCritical() || first.isHigh()).isTrue();

        assertThat(result.totalCount()).isEqualTo(1);
        assertThat(result.criticalCount()).isEqualTo(1);
        assertThat(result.highCount()).isEqualTo(0);
        assertThat(result.hasCritical()).isTrue();
        assertThat(result.hasHigh()).isFalse();
        SecretsScanner.SecretFinding f = result.findings().get(0);
        assertThat(f.patternName()).isEqualTo("AWS Access Key ID");
        assertThat(f.matchedText()).isEqualTo("AKIAIOSFODNN7EXAMPLE");
        assertThat(f.lineNumber()).isGreaterThan(0);
        assertThat(f.filePath()).contains("Config.java");
        assertThat(f.severity()).isEqualTo(SecretsScanner.Severity.CRITICAL);
        assertThat(f.isCritical()).isTrue();
        assertThat(f.isHigh()).isFalse();
        String summary = result.toSummary();
        assertThat(summary).contains("AWS Access Key ID");
        assertThat(summary).contains("Critical: 1");
        assertThat(summary).contains("AKIA");
        assertThat(summary).contains("Total findings: 1");

        SecretsScanner.SecretFinding high = new SecretsScanner.SecretFinding("P","m",1,"f", SecretsScanner.Severity.HIGH);
        assertThat(high.isCritical()).isFalse();
        assertThat(high.isHigh()).isTrue();
    }

    @Test
    void scan_emptyResultBoundaries() throws IOException {
        TargetProject project = createProjectWithFile("src/main/java/com/example/Clean.java", """
            public class Clean { String ok = "hello"; }
            """);
        SecretsScanner.ScanResult result = new SecretsScanner().scan(project);
        assertThat(result.totalCount()).isEqualTo(0);
        assertThat(result.criticalCount()).isEqualTo(0);
        assertThat(result.highCount()).isEqualTo(0);
        assertThat(result.hasCritical()).isFalse();
        assertThat(result.hasHigh()).isFalse();
        assertThat(result.findings()).isEmpty();
    }

    private TargetProject createProjectWithFile(String relativePath, String content) throws IOException {
        Path projectRoot = tempDir.resolve("test-project");
        Files.createDirectories(projectRoot);
        
        Path file = projectRoot.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
        
        // Create minimal pom.xml
        Files.writeString(projectRoot.resolve("pom.xml"), """
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>test-project</artifactId>
                <version>1.0.0</version>
            </project>
            """);
        
        return TargetProject.discover(projectRoot).orElseThrow();
    }
}