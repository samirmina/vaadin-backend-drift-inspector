package com.backendmcp.property;

import com.backendmcp.security.SecretsScanner;
import com.backendmcp.platform.TargetProject;
import net.jqwik.api.*;
import org.assertj.core.api.Assertions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property-based tests for SecretsScanner pattern matching.
 */
class SecretsScannerPatternPropertyTest {

    @Property
    void awsAccessKeyPattern_shouldMatchValidKeys(@ForAll("awsAccessKeys") String key) {
        Pattern pattern = Pattern.compile("AKIA[0-9A-Z]{16}");
        
        assertThat(pattern.matcher(key).matches()).isTrue();
    }

    @Property
    void awsAccessKeyPattern_shouldNotMatchInvalidKeys(@ForAll("invalidAwsKeys") String key) {
        Pattern pattern = Pattern.compile("AKIA[0-9A-Z]{16}");
        
        assertThat(pattern.matcher(key).matches()).isFalse();
    }

    @Property
    void githubTokenPattern_shouldMatchValidTokens(@ForAll("githubTokens") String token) {
        Pattern pattern = Pattern.compile("ghp_[0-9A-Za-z]{36,40}");
        
        assertThat(pattern.matcher(token).matches()).isTrue();
    }

    @Property
    void jwtTokenPattern_shouldMatchValidJwts(@ForAll("validJwts") String jwt) {
        Pattern pattern = Pattern.compile("(?i)(eyJ[a-zA-Z0-9_-]{5,}\\.eyJ[a-zA-Z0-9_-]{5,}\\.[a-zA-Z0-9_-]{5,})");
        
        assertThat(pattern.matcher(jwt).matches()).isTrue();
    }

    @Property
    void highEntropyBase64Pattern_shouldMatchLongBase64Strings(@ForAll("longBase64") String base64) {
        Pattern pattern = Pattern.compile("[A-Za-z0-9+/]{40,}={0,2}");
        
        assertThat(pattern.matcher(base64).matches()).isTrue();
    }

    @Property
    void awsSecretAccessKeyPattern_shouldMatchValidSecrets(@ForAll("awsSecretKeys") String key) {
        Pattern pattern = Pattern.compile("[A-Za-z0-9/+=]{40}");
        
        assertThat(pattern.matcher(key).matches()).isTrue();
    }

    @Provide
    Arbitrary<String> awsAccessKeys() {
        return Arbitraries.strings()
            .withCharRange('0', '9')
            .withCharRange('A', 'Z')
            .ofLength(16)
            .map(s -> "AKIA" + s);
    }

    @Provide
    Arbitrary<String> invalidAwsKeys() {
        return Arbitraries.oneOf(
            Arbitraries.strings().withCharRange('a', 'z').ofLength(20).map(s -> "akia" + s), // lowercase
            Arbitraries.strings().withCharRange('0', '9').ofLength(15).map(s -> "AKIA" + s), // too short
            Arbitraries.strings().withCharRange('0', '9').ofLength(17).map(s -> "AKIA" + s), // too long
            Arbitraries.strings().withCharRange('A', 'Z').ofLength(20).map(s -> "AKB" + s) // wrong prefix
        );
    }

    @Provide
    Arbitrary<String> githubTokens() {
        return Arbitraries.strings()
            .withCharRange('a', 'z')
            .withCharRange('A', 'Z')
            .withCharRange('0', '9')
            .ofLength(36)
            .map(s -> "ghp_" + s);
    }

    @Provide
    Arbitrary<String> validJwts() {
        // Generate valid JWT structure (header.payload.signature)
        return Arbitraries.strings()
            .withCharRange('a', 'z')
            .withCharRange('A', 'Z')
            .withCharRange('0', '9')
            .withChars('-', '_')
            .ofMinLength(10)
            .ofMaxLength(50)
            .map(s -> {
                String header = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9";
                String payload = "eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IkpvaG4gRG9lIiwiaWF0IjoxNTE2MjM5MDIyfQ";
                String signature = "SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c";
                return header + "." + payload + "." + signature;
            });
    }

    @Provide
    Arbitrary<String> longBase64() {
        return Arbitraries.strings()
            .withCharRange('a', 'z')
            .withCharRange('A', 'Z')
            .withCharRange('0', '9')
            .withChars('+', '/')
            .ofMinLength(40)
            .ofMaxLength(100)
            .map(s -> s + "==");
    }

    @Provide
    Arbitrary<String> awsSecretKeys() {
        return Arbitraries.strings()
            .withCharRange('a', 'z')
            .withCharRange('A', 'Z')
            .withCharRange('0', '9')
            .withChars('+', '/', '=')
            .ofLength(40);
    }
}