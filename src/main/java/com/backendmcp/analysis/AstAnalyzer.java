package com.backendmcp.analysis;

import com.backendmcp.model.FrontendElement;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AstAnalyzer {

    public record FrontendAnalysis(
        List<FrontendElement> apiCalls,
        List<FrontendElement> components,
        List<FrontendElement> unusedElements,
        List<String> filePaths
    ) {}

    private static final Pattern FETCH_PATTERN = Pattern.compile("fetch\\s*\\(\\s*[\"']([^\"']+)[\"']");
    private static final Pattern AXIOS_PATTERN = Pattern.compile("axios\\.(get|post|put|delete|patch)\\s*\\(\\s*[\"']([^\"']+)[\"']");
    private static final Pattern HTTP_PATTERN = Pattern.compile("http\\.(get|post|put|delete|patch)\\s*\\(\\s*[\"']([^\"']+)[\"']");
    private static final Pattern ENDPOINT_PATTERN = Pattern.compile("(/api/|/v\\d+/|/rest/|/graphql)");

    public FrontendAnalysis analyze(File frontendRoot) {
        List<FrontendElement> apiCalls = new ArrayList<>();
        List<FrontendElement> components = new ArrayList<>();
        List<FrontendElement> unusedElements = new ArrayList<>();
        List<String> filePaths = new ArrayList<>();

        try {
            Files.walk(frontendRoot.toPath())
                .filter(Files::isRegularFile)
                .filter(this::isAnalyzableFile)
                .forEach(file -> {
                    filePaths.add(file.toString());
                    analyzeFile(file, apiCalls, components, unusedElements);
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk frontend directory", e);
        }

        return new FrontendAnalysis(apiCalls, components, unusedElements, filePaths);
    }

    private boolean isAnalyzableFile(Path path) {
        String name = path.getFileName().toString();
        return name.endsWith(".js") || name.endsWith(".ts") || name.endsWith(".jsx") || name.endsWith(".tsx") ||
               name.endsWith(".java") || name.endsWith(".vue") || name.endsWith(".svelte");
    }

    private void analyzeFile(Path file, List<FrontendElement> apiCalls, List<FrontendElement> components, List<FrontendElement> unusedElements) {
        try {
            String content = Files.readString(file);
            String relativePath = file.toString();

            detectApiCalls(content, relativePath, apiCalls);
            detectComponents(content, relativePath, components);
            detectUnusedExports(content, relativePath, unusedElements);

            if (file.toString().endsWith(".java")) {
                analyzeJavaFile(file, apiCalls, components, unusedElements);
            }
        } catch (IOException e) {
            // Skip unreadable files
        }
    }

    private void detectApiCalls(String content, String filePath, List<FrontendElement> apiCalls) {
        Matcher matcher = FETCH_PATTERN.matcher(content);
        while (matcher.find()) {
            if (matcher.groupCount() >= 1 && matcher.group(1) != null) {
                String url = matcher.group(1);
                if (ENDPOINT_PATTERN.matcher(url).find()) {
                    apiCalls.add(new FrontendElement(
                        filePath, "API_CALL", "fetch", url,
                        "References backend endpoint", FrontendElement.Severity.MEDIUM
                    ));
                }
            }
        }

        matcher = AXIOS_PATTERN.matcher(content);
        while (matcher.find()) {
            if (matcher.groupCount() >= 2 && matcher.group(2) != null) {
                String url = matcher.group(2);
                String method = matcher.group(1) != null ? matcher.group(1) : "unknown";
                if (ENDPOINT_PATTERN.matcher(url).find()) {
                    apiCalls.add(new FrontendElement(
                        filePath, "API_CALL", "axios." + method, url,
                        "References backend endpoint", FrontendElement.Severity.MEDIUM
                    ));
                }
            }
        }

        matcher = HTTP_PATTERN.matcher(content);
        while (matcher.find()) {
            if (matcher.groupCount() >= 2 && matcher.group(2) != null) {
                String url = matcher.group(2);
                String method = matcher.group(1) != null ? matcher.group(1) : "unknown";
                if (ENDPOINT_PATTERN.matcher(url).find()) {
                    apiCalls.add(new FrontendElement(
                        filePath, "API_CALL", "http." + method, url,
                        "References backend endpoint", FrontendElement.Severity.MEDIUM
                    ));
                }
            }
        }
    }

    private void detectComponents(String content, String filePath, List<FrontendElement> components) {
        var reactComponentPattern = Pattern.compile("(?:export\\s+)?(?:const|function)\\s+([A-Z][a-zA-Z0-9]*)\\s*[=:]\\s*(?:\\([^)]*\\)\\s*=>|function\\s*\\([^)]*\\))\\s*\\{");
        var matcher = reactComponentPattern.matcher(content);
        while (matcher.find()) {
            if (matcher.group(1) != null) {
                components.add(new FrontendElement(
                    filePath, "REACT_COMPONENT", matcher.group(1), "",
                    "Frontend UI component", FrontendElement.Severity.LOW
                ));
            }
        }

        var vuePattern = Pattern.compile("export\\s+default\\s+\\{\\s*name\\s*:\\s*[\"']([^\"']+)[\"']");
        matcher = vuePattern.matcher(content);
        while (matcher.find()) {
            if (matcher.group(1) != null) {
                components.add(new FrontendElement(
                    filePath, "VUE_COMPONENT", matcher.group(1), "",
                    "Vue component", FrontendElement.Severity.LOW
                ));
            }
        }
    }

    private void detectUnusedExports(String content, String filePath, List<FrontendElement> unusedElements) {
        var exportPattern = Pattern.compile("export\\s+(?:const|function|class|default)\\s+([a-zA-Z_$][a-zA-Z0-9_$]*)");
        var matcher = exportPattern.matcher(content);
        while (matcher.find()) {
            if (matcher.group(1) != null) {
                unusedElements.add(new FrontendElement(
                    filePath, "EXPORT", matcher.group(1), "",
                    "Exported but may be unused", FrontendElement.Severity.LOW
                ));
            }
        }
    }

    private void analyzeJavaFile(Path file, List<FrontendElement> apiCalls, List<FrontendElement> components, List<FrontendElement> unusedElements) {
        try {
            JavaParser parser = new JavaParser();
            CompilationUnit cu = parser.parse(file.toFile()).getResult().orElseThrow();
            
            cu.findAll(MethodCallExpr.class).forEach(call -> {
                if (call.getNameAsString().matches("get|post|put|delete|patch")) {
                    call.getArguments().forEach(arg -> {
                        if (arg instanceof StringLiteralExpr str) {
                            String url = str.asString();
                            if (ENDPOINT_PATTERN.matcher(url).find()) {
                                apiCalls.add(new FrontendElement(
                                    file.toString(), "JAVA_HTTP_CALL", call.getNameAsString(), url,
                                    "Java HTTP client call", FrontendElement.Severity.MEDIUM
                                ));
                            }
                        }
                    });
                }
            });
        } catch (Exception e) {
            // Skip parse errors
        }
    }
}
