package com.backendmcp.generator;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Generates Spring MVC controller source files for Vaadin views that lack
 * corresponding backend endpoints. Helps close cross-tier mapping gaps
 * identified by {@code verify_cross_tier}.
 */
public final class ControllerGenerator {

    private static final Logger log = LoggerFactory.getLogger(ControllerGenerator.class);

    private ControllerGenerator() {}

    /**
     * Result of controller generation.
     */
    public static class GenerationResult {
        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
        public final String schemaVersion;
        public final boolean success;
        public final List<String> generatedFiles;
        public final List<String> skippedViews;
        public final List<String> errors;

        public GenerationResult(boolean success, List<String> generatedFiles,
                                List<String> skippedViews, List<String> errors) {
            this("2.0", success, generatedFiles, skippedViews, errors);
        }

        public GenerationResult(String schemaVersion, boolean success, List<String> generatedFiles,
                                List<String> skippedViews, List<String> errors) {
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
            this.success = success;
            this.generatedFiles = generatedFiles == null ? List.of() : generatedFiles;
            this.skippedViews = skippedViews == null ? List.of() : skippedViews;
            this.errors = errors == null ? List.of() : errors;
        }

        public String schemaVersion() { return schemaVersion; }
        public String toSummary() {
            return "GenerationResult[schemaVersion=" + schemaVersion + ", success=" + success + ", generated=" + generatedFiles.size() + ", errors=" + errors.size() + "]";
        }
    }

    /**
     * Generates controller endpoints for Vaadin views that don't have matching
     * backend endpoints.
     *
     * @param backendRoot path to backend source root
     * @param vaadinRoot  path to Vaadin source root
     * @param outputDir   directory to write generated controller files
     * @return generation result with list of created files
     */
    public static GenerationResult generate(Path backendRoot, Path vaadinRoot, Path outputDir) {
        List<String> generatedFiles = new ArrayList<>();
        List<String> skippedViews = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        try {
            BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendRoot);
            BackendModel backendModel = backendAnalyzer.analyze(backendRoot);

            VaadinAnalyzer vaadinAnalyzer = new VaadinAnalyzer();
            VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinRoot);

            // Collect existing endpoint paths
            Set<String> existingPaths = backendModel.endpoints().stream()
                    .map(ControllerEndpoint::path)
                    .filter(p -> p != null && !p.isEmpty())
                    .collect(Collectors.toCollection(TreeSet::new));

            // Find Vaadin views without matching endpoints
            List<VaadinView> viewsWithoutEndpoints = vaadinModel.views().stream()
                    .filter(view -> view.routePath() != null && !view.routePath().isEmpty())
                    .filter(view -> !existingPaths.contains(view.routePath()))
                    .collect(Collectors.toList());

            if (viewsWithoutEndpoints.isEmpty()) {
                skippedViews.add("No Vaadin views missing backend endpoints");
                return new GenerationResult(true, generatedFiles, skippedViews, errors);
            }

            // Ensure output directory exists
            if (outputDir != null && !Files.exists(outputDir)) {
                Files.createDirectories(outputDir);
            }

            for (VaadinView view : viewsWithoutEndpoints) {
                try {
                    String simpleViewClass = view.viewClass();
                    int lastDot = simpleViewClass.lastIndexOf('.');
                    if (lastDot >= 0) {
                        simpleViewClass = simpleViewClass.substring(lastDot + 1);
                    }
                    String controllerClassName = simpleViewClass.replace("View", "") + "Controller";
                    if (controllerClassName.equals(simpleViewClass)) {
                        controllerClassName = simpleViewClass + "Controller";
                    }

                    Path outputFile = outputDir != null
                            ? outputDir.resolve(controllerClassName + ".java")
                            : Path.of(controllerClassName + ".java");

                    String controllerSource = generateControllerSource(
                            controllerClassName, view.routePath(), simpleViewClass);

                    if (outputDir != null) {
                        Files.writeString(outputFile, controllerSource);
                    } else {
                        log.info("Generated controller source for {}:\n{}", controllerClassName, controllerSource);
                    }

                    generatedFiles.add(outputFile.toString());
                } catch (Exception e) {
                    errors.add("Failed to generate controller for " + view.viewClass() + ": " + e.getMessage());
                }
            }

        } catch (Exception e) {
            errors.add("Generation failed: " + e.getMessage());
        }

        boolean success = errors.isEmpty();
        return new GenerationResult(success, generatedFiles, skippedViews, errors);
    }

    private static String generateControllerSource(String className, String routePath, String viewClass) {
        String packageName = "com.backendmcp.controller.generated";
        // Convert route path to camelCase method name: /user-form -> userForm
        String methodName = toCamelCase(routePath);

        return """
                package %s;

                import org.springframework.http.MediaType;
                import org.springframework.http.ResponseEntity;
                import org.springframework.web.bind.annotation.GetMapping;
                import org.springframework.web.bind.annotation.RequestMapping;
                import org.springframework.web.bind.annotation.RestController;

                /**
                 * Auto-generated controller for Vaadin view: %s
                 * Route: %s
                 * <p>
                 * Generated by backend-mcp generate_controller tool.
                 * Review and customize before production use.
                 */
                @RestController
                @RequestMapping("%s")
                public class %s {

                    /**
                     * Handles GET requests for the %s Vaadin view.
                     */
                    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
                    public ResponseEntity<Object> %s() {
                        return ResponseEntity.ok().build();
                    }
                }
                """.formatted(
                packageName,
                viewClass,
                routePath,
                routePath,
                className,
                viewClass,
                methodName
        );
    }

    private static String toCamelCase(String routePath) {
        String path = routePath.startsWith("/") ? routePath.substring(1) : routePath;
        String[] parts = path.split("[^a-zA-Z0-9]+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) continue;
            if (i == 0) {
                sb.append(Character.toLowerCase(part.charAt(0)));
                if (part.length() > 1) sb.append(part.substring(1));
            } else {
                sb.append(Character.toUpperCase(part.charAt(0)));
                if (part.length() > 1) sb.append(part.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.toString();
    }
}
