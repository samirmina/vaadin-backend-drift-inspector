package com.backendmcp.vaadin.generator;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.NavigationItem;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Generates Vaadin navigation structure from backend endpoints and existing
 * Vaadin views.
 * <p>
 * Produces:
 * <ul>
 *   <li>{@code MainView} — root layout with {@code AppLayout} drawer</li>
 *   <li>Route registration for all discovered views</li>
 *   <li>Menu items derived from backend endpoints and Vaadin navigation</li>
 *   <li>Breadcrumbs and active route tracking</li>
 * </ul>
 */
public final class VaadinNavigationGenerator {

    private VaadinNavigationGenerator() {}

    public static class GenerationResult {
        @JsonProperty("schemaVersion")
        public final String schemaVersion;
        public final boolean success;
        public final List<String> generatedFiles;
        public final List<String> errors;

        public GenerationResult(boolean success, List<String> generatedFiles, List<String> errors) {
            this("2.0", success, generatedFiles, errors);
        }

        public GenerationResult(String schemaVersion, boolean success, List<String> generatedFiles, List<String> errors) {
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
            this.success = success;
            this.generatedFiles = generatedFiles == null ? List.of() : List.copyOf(generatedFiles);
            this.errors = errors == null ? List.of() : List.copyOf(errors);
        }

        public String schemaVersion() { return schemaVersion; }
        public boolean success() { return success; }
        public List<String> generatedFiles() { return generatedFiles; }
        public List<String> errors() { return errors; }

        public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("Schema Version: ").append(schemaVersion).append("\n");
            sb.append("Success: ").append(success).append("\n");
            sb.append("Generated files: ").append(generatedFiles.size()).append("\n");
            sb.append("Errors: ").append(errors.size()).append("\n");
            for (String e : errors) sb.append("  - ").append(e).append("\n");
            return sb.toString();
        }
    }

    public static GenerationResult generate(Path vaadinRoot, Path backendRoot) {
        List<String> generatedFiles = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        try {
            VaadinAnalyzer vaadinAnalyzer = new VaadinAnalyzer();
            VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinRoot);

            List<NavigationItem> navItems = new ArrayList<>(vaadinModel.navigation());

            // Enrich with backend endpoints that don't have matching Vaadin views
            if (backendRoot != null) {
                try {
                    BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendRoot);
                    BackendModel backendModel = backendAnalyzer.analyze(backendRoot);

                    Set<String> existingRoutes = vaadinModel.views().stream()
                            .map(VaadinView::routePath)
                            .filter(r -> r != null && !r.isEmpty())
                            .collect(Collectors.toCollection(TreeSet::new));

                    for (ControllerEndpoint endpoint : backendModel.endpoints()) {
                        String path = endpoint.path();
                        if (path != null && !path.isEmpty() && !existingRoutes.contains(path)) {
                            navItems.add(new NavigationItem(path, "GeneratedView", null));
                        }
                    }
                } catch (Exception ignored) {
                    // Backend analysis optional for nav generation
                }
            }

            if (navItems.isEmpty()) {
                return new GenerationResult(true, generatedFiles,
                        List.of("No navigation items found"));
            }

            // Generate MainView
            String mainViewSource = generateMainView("MainView", navItems);
            Path mainViewFile = vaadinRoot.resolve("MainView.java");
            writeFile(mainViewFile, mainViewSource, generatedFiles);

            // Generate navigation registry
            String registrySource = generateNavigationRegistry("NavigationRegistry", navItems);
            Path registryFile = vaadinRoot.resolve("NavigationRegistry.java");
            writeFile(registryFile, registrySource, generatedFiles);

        } catch (Exception e) {
            errors.add("Navigation generation failed: " + e.getMessage());
        }

        boolean success = errors.isEmpty();
        return new GenerationResult(success, generatedFiles, errors);
    }

    private static void writeFile(Path file, String content, List<String> generatedFiles)
            throws IOException {
        if (content == null || content.isEmpty()) return;
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
        generatedFiles.add(file.toString());
    }

    private static String generateMainView(String className, List<NavigationItem> items) {
        StringBuilder menuItems = new StringBuilder();
        for (NavigationItem item : items) {
            String label = menuLabel(item.route());
            menuItems.append("""
                        addNavItem("%s", "%s", "%s");
                        """.formatted(label, item.route(), iconForRoute(item.route())));
        }

        return """
                package com.backendmcp.vaadin;

                import com.backendmcp.vaadin.layout.AppLayout;
                import com.vaadin.flow.router.PageTitle;
                import com.vaadin.flow.router.Route;

                /**
                 * Main application view with navigation drawer.
                 * <p>
                 * Extend this class or set it as your root route.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_navigation tool.
                 * Review and customize before production use.
                 */
                @Route("")
                @PageTitle("Home")
                public class %s extends AppLayout {

                    public %s() {
                        %s
                    }
                }
                """.formatted(className, className, menuItems);
    }

    private static String generateNavigationRegistry(String className, List<NavigationItem> items) {
        StringBuilder registrations = new StringBuilder();
        for (NavigationItem item : items) {
            registrations.append("""
                        registerRoute("%s", "%s");
                        """.formatted(item.route(), item.viewClass()));
        }

        return """
                package com.backendmcp.vaadin;

                import java.util.HashMap;
                import java.util.Map;

                /**
                 * Central navigation route registry.
                 * <p>
                 * Maps route paths to view classes for programmatic navigation.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_navigation tool.
                 */
                public class %s {

                    private static final Map<String, String> ROUTES = new HashMap<>();

                    static {
                        %s
                    }

                    public static String viewForRoute(String route) {
                        return ROUTES.get(route);
                    }

                    public static boolean isRegistered(String route) {
                        return ROUTES.containsKey(route);
                    }

                    public static java.util.List<String> allRoutes() {
                        return java.util.List.copyOf(ROUTES.keySet());
                    }

                    private %s() {}
                }
                """.formatted(className, registrations, className);
    }

    private static String menuLabel(String route) {
        if (route == null || route.isEmpty() || route.equals("/")) return "Home";
        String path = route.startsWith("/") ? route.substring(1) : route;
        String[] parts = path.split("/");
        String last = parts[parts.length - 1];
        return Character.toUpperCase(last.charAt(0)) + last.substring(1);
    }

    private static String iconForRoute(String route) {
        if (route == null || route.isEmpty() || route.equals("/")) return "HOME";
        String lower = route.toLowerCase();
        if (lower.contains("user")) return "USER";
        if (lower.contains("order") || lower.contains("cart")) return "SHOPPING_CART";
        if (lower.contains("product")) return "BOX";
        if (lower.contains("setting")) return "SETTINGS";
        if (lower.contains("report") || lower.contains("analytics")) return "CHART";
        if (lower.contains("document") || lower.contains("file")) return "FILE";
        if (lower.contains("message") || lower.contains("chat")) return "CHAT";
        if (lower.contains("calendar") || lower.contains("date")) return "CALENDAR";
        if (lower.contains("admin")) return "LOCK";
        return "HOME";
    }
}
