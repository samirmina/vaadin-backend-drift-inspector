package com.backendmcp.vaadin.generator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Generates a complete Vaadin theme as Java source classes.
 * <p>
 * Produces:
 * <ul>
 *   <li>A custom {@code @Theme} annotation subclass extending Lumo</li>
 *   <li>Theme property overrides (primary color, font, spacing, border-radius)</li>
 *   <li>Component style utility classes</li>
 *   <li>Dark mode variant classes</li>
 * </ul>
 * All output is pure Java — no CSS files required.
 */
public final class VaadinThemeGenerator {

    private VaadinThemeGenerator() {}

    /**
     * Result of theme generation.
     */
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

    /**
     * Generates Vaadin theme classes.
     *
     * @param vaadinRoot path to Vaadin source root (for context)
     * @param outputDir  directory to write generated theme files
     * @return generation result
     */
    public static GenerationResult generate(Path vaadinRoot, Path outputDir) {
        List<String> generatedFiles = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        try {
            if (outputDir != null && !Files.exists(outputDir)) {
                Files.createDirectories(outputDir);
            }
            Path themeDir = outputDir != null
                    ? outputDir.resolve("theme")
                    : Path.of("theme");
            if (outputDir != null) {
                Files.createDirectories(themeDir);
            }

            // 1. Custom theme annotation class
            String themeSource = generateThemeAnnotation("AppTheme");
            Path themeFile = themeDir.resolve("AppTheme.java");
            writeFile(themeFile, themeSource, generatedFiles);

            // 2. Theme constants / token class
            String tokensSource = generateThemeTokens("AppThemeTokens");
            Path tokensFile = themeDir.resolve("AppThemeTokens.java");
            writeFile(tokensFile, tokensSource, generatedFiles);

            // 3. Component style utility class
            String stylesSource = generateComponentStyles("AppComponentStyles");
            Path stylesFile = themeDir.resolve("AppComponentStyles.java");
            writeFile(stylesFile, stylesSource, generatedFiles);

            // 4. Dark mode variant
            String darkSource = generateDarkModeVariant("AppDarkTheme");
            Path darkFile = themeDir.resolve("AppDarkTheme.java");
            writeFile(darkFile, darkSource, generatedFiles);

        } catch (Exception e) {
            errors.add("Theme generation failed: " + e.getMessage());
        }

        boolean success = errors.isEmpty();
        return new GenerationResult(success, generatedFiles, errors);
    }

    private static void writeFile(Path file, String content, List<String> generatedFiles)
            throws IOException {
        if (content == null || content.isEmpty()) return;
        if (Files.exists(file.getParent()) == false) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, content);
        generatedFiles.add(file.toString());
    }

    private static String generateThemeAnnotation(String className) {
        return """
                package com.backendmcp.vaadin.theme;

                import com.vaadin.flow.component.dependency.NpmPackage;
                import com.vaadin.flow.theme.Theme;
                import com.vaadin.flow.theme.lumo.Lumo;

                /**
                 * Custom Vaadin theme annotation extending Lumo.
                 * <p>
                 * Apply this annotation to your main UI layout or {@code @Route}
                 * view to activate the professional design system.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_theme tool.
                 * Review and customize before production use.
                 */
                @Theme(value = Lumo.class, variant = "light")
                @NpmPackage(value = "@vaadin/theme", version = "24.4.x")
                public @interface %s {
                    String value() default "light";
                }
                """.formatted(className);
    }

    private static String generateThemeTokens(String className) {
        return """
                package com.backendmcp.vaadin.theme;

                import com.vaadin.flow.component.Component;
                import com.vaadin.flow.component.UI;
                import com.vaadin.flow.dom.Element;

                /**
                 * Design tokens for the professional Vaadin theme.
                 * <p>
                 * Call {@code AppThemeTokens.apply(UI.getCurrent())} from your
                 * main layout constructor to activate the design system.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_theme tool.
                 */
                public final class %s {

                    // Color palette
                    public static final String PRIMARY = "#2563eb";
                    public static final String PRIMARY_DARK = "#1d4ed8";
                    public static final String PRIMARY_LIGHT = "#dbeafe";
                    public static final String SUCCESS = "#059669";
                    public static final String WARNING = "#d97706";
                    public static final String ERROR = "#dc2626";
                    public static final String SURFACE = "#ffffff";
                    public static final String SURFACE_VARIANT = "#f8fafc";
                    public static final String ON_PRIMARY = "#ffffff";
                    public static final String ON_SURFACE = "#0f172a";
                    public static final String ON_SURFACE_VARIANT = "#64748b";
                    public static final String OUTLINE = "#e2e8f0";
                    public static final String OUTLINE_VARIANT = "#cbd5e1";

                    // Typography
                    public static final String FONT_FAMILY = "Inter, system-ui, -apple-system, sans-serif";
                    public static final String H1_SIZE = "2.5rem";
                    public static final String H2_SIZE = "2rem";
                    public static final String H3_SIZE = "1.75rem";
                    public static final String BODY_SIZE = "1rem";
                    public static final String CAPTION_SIZE = "0.875rem";

                    // Spacing (8px grid)
                    public static final String SPACE_1 = "0.5rem";
                    public static final String SPACE_2 = "1rem";
                    public static final String SPACE_3 = "1.5rem";
                    public static final String SPACE_4 = "2rem";
                    public static final String SPACE_6 = "3rem";
                    public static final String SPACE_8 = "4rem";

                    // Border radius
                    public static final String RADIUS_SM = "0.375rem";
                    public static final String RADIUS_MD = "0.5rem";
                    public static final String RADIUS_LG = "0.75rem";
                    public static final String RADIUS_XL = "1rem";
                    public static final String RADIUS_FULL = "9999px";

                    // Shadows
                    public static final String SHADOW_SM = "0 1px 2px 0 rgb(0 0 0 / 0.05)";
                    public static final String SHADOW_MD = "0 4px 6px -1px rgb(0 0 0 / 0.1), 0 2px 4px -2px rgb(0 0 0 / 0.1)";
                    public static final String SHADOW_LG = "0 10px 15px -3px rgb(0 0 0 / 0.1), 0 4px 6px -4px rgb(0 0 0 / 0.1)";

                    private %s() {}

                    /**
                     * Applies all CSS custom properties (design tokens) to the
                     * given UI instance.
                     */
                    public static void apply(UI ui) {
                        Element style = ui.getElement().getStyle();
                        style.set("--app-primary", PRIMARY);
                        style.set("--app-primary-dark", PRIMARY_DARK);
                        style.set("--app-primary-light", PRIMARY_LIGHT);
                        style.set("--app-success", SUCCESS);
                        style.set("--app-warning", WARNING);
                        style.set("--app-error", ERROR);
                        style.set("--app-surface", SURFACE);
                        style.set("--app-surface-variant", SURFACE_VARIANT);
                        style.set("--app-on-primary", ON_PRIMARY);
                        style.set("--app-on-surface", ON_SURFACE);
                        style.set("--app-on-surface-variant", ON_SURFACE_VARIANT);
                        style.set("--app-outline", OUTLINE);
                        style.set("--app-outline-variant", OUTLINE_VARIANT);
                        style.set("--app-font-family", FONT_FAMILY);
                        style.set("--app-h1-size", H1_SIZE);
                        style.set("--app-h2-size", H2_SIZE);
                        style.set("--app-h3-size", H3_SIZE);
                        style.set("--app-body-size", BODY_SIZE);
                        style.set("--app-caption-size", CAPTION_SIZE);
                        style.set("--app-space-1", SPACE_1);
                        style.set("--app-space-2", SPACE_2);
                        style.set("--app-space-3", SPACE_3);
                        style.set("--app-space-4", SPACE_4);
                        style.set("--app-space-6", SPACE_6);
                        style.set("--app-space-8", SPACE_8);
                        style.set("--app-radius-sm", RADIUS_SM);
                        style.set("--app-radius-md", RADIUS_MD);
                        style.set("--app-radius-lg", RADIUS_LG);
                        style.set("--app-radius-xl", RADIUS_XL);
                        style.set("--app-radius-full", RADIUS_FULL);
                        style.set("--app-shadow-sm", SHADOW_SM);
                        style.set("--app-shadow-md", SHADOW_MD);
                        style.set("--app-shadow-lg", SHADOW_LG);
                    }
                }
                """.formatted(className, className);
    }

    private static String generateComponentStyles(String className) {
        return """
                package com.backendmcp.vaadin.theme;

                import com.vaadin.flow.component.Component;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.card.Card;
                import com.vaadin.flow.component.html.Div;
                import com.vaadin.flow.component.html.H1;
                import com.vaadin.flow.component.html.H2;
                import com.vaadin.flow.component.html.Span;
                import com.vaadin.flow.component.textfield.TextField;
                import com.vaadin.flow.dom.Element;

                /**
                 * Utility methods for applying consistent component styling
                 * using the AppThemeTokens design system.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_theme tool.
                 */
                public final class %s {

                    private %s() {}

                    public static void primaryButton(Button button) {
                        button.addClassNames("app-button-primary");
                        button.getStyle()
                            .set("background-color", "var(--app-primary)")
                            .set("color", "var(--app-on-primary)")
                            .set("border", "none")
                            .set("border-radius", "var(--app-radius-md)")
                            .set("padding", "var(--app-space-1) var(--app-space-3)")
                            .set("font-weight", "500")
                            .set("font-size", "var(--app-body-size)")
                            .set("box-shadow", "var(--app-shadow-sm)")
                            .set("transition", "all 0.2s ease");
                    }

                    public static void secondaryButton(Button button) {
                        button.addClassNames("app-button-secondary");
                        button.getStyle()
                            .set("background-color", "transparent")
                            .set("color", "var(--app-on-surface)")
                            .set("border", "1px solid var(--app-outline)")
                            .set("border-radius", "var(--app-radius-md)")
                            .set("padding", "var(--app-space-1) var(--app-space-3)")
                            .set("font-weight", "500")
                            .set("font-size", "var(--app-body-size)");
                    }

                    public static void dangerButton(Button button) {
                        button.addClassNames("app-button-danger");
                        button.getStyle()
                            .set("background-color", "var(--app-error)")
                            .set("color", "var(--app-on-primary)")
                            .set("border", "none")
                            .set("border-radius", "var(--app-radius-md)")
                            .set("padding", "var(--app-space-1) var(--app-space-3)")
                            .set("font-weight", "500")
                            .set("font-size", "var(--app-body-size)");
                    }

                    public static void surfaceCard(Card card) {
                        card.addClassNames("app-card-surface");
                        card.getStyle()
                            .set("background-color", "var(--app-surface)")
                            .set("border", "1px solid var(--app-outline-variant)")
                            .set("border-radius", "var(--app-radius-lg)")
                            .set("box-shadow", "var(--app-shadow-md)")
                            .set("padding", "var(--app-space-3)");
                    }

                    public static void elevationCard(Card card) {
                        card.addClassNames("app-card-elevation");
                        card.getStyle()
                            .set("background-color", "var(--app-surface)")
                            .set("border", "none")
                            .set("border-radius", "var(--app-radius-xl)")
                            .set("box-shadow", "var(--app-shadow-lg)")
                            .set("padding", "var(--app-space-4)");
                    }

                    public static void h1Heading(H1 heading) {
                        heading.getStyle()
                            .set("font-family", "var(--app-font-family)")
                            .set("font-size", "var(--app-h1-size)")
                            .set("font-weight", "700")
                            .set("color", "var(--app-on-surface)")
                            .set("margin", "0 0 var(--app-space-3) 0");
                    }

                    public static void h2Heading(H2 heading) {
                        heading.getStyle()
                            .set("font-family", "var(--app-font-family)")
                            .set("font-size", "var(--app-h2-size)")
                            .set("font-weight", "600")
                            .set("color", "var(--app-on-surface)")
                            .set("margin", "0 0 var(--app-space-2) 0");
                    }

                    public static void captionText(Span caption) {
                        caption.getStyle()
                            .set("font-family", "var(--app-font-family)")
                            .set("font-size", "var(--app-caption-size)")
                            .set("color", "var(--app-on-surface-variant)")
                            .set("margin", "0");
                    }

                    public static void textFieldInput(TextField field) {
                        field.getStyle()
                            .set("--lumo-font-family", "var(--app-font-family)")
                            .set("--lumo-font-size", "var(--app-body-size)")
                            .set("--lumo-input-border-color", "var(--app-outline)")
                            .set("--lumo-input-border-radius", "var(--app-radius-md)");
                    }

                    public static void contentPage(Div page) {
                        page.getStyle()
                            .set("font-family", "var(--app-font-family)")
                            .set("color", "var(--app-on-surface)")
                            .set("background-color", "var(--app-surface-variant)")
                            .set("min-height", "100vh")
                            .set("padding", "var(--app-space-4)");
                    }

                    /**
                     * Applies elevation shadow to any component.
                     */
                    public static void elevation(Component component, String level) {
                        Element style = component.getStyle();
                        switch (level) {
                            case "sm" -> style.set("box-shadow", "var(--app-shadow-sm)");
                            case "md" -> style.set("box-shadow", "var(--app-shadow-md)");
                            case "lg" -> style.set("box-shadow", "var(--app-shadow-lg)");
                            default -> style.set("box-shadow", "none");
                        }
                    }
                }
                """.formatted(className, className);
    }

    private static String generateDarkModeVariant(String className) {
        return """
                package com.backendmcp.vaadin.theme;

                import com.vaadin.flow.component.UI;
                import com.vaadin.flow.dom.Element;

                /**
                 * Dark mode variant for the AppTheme design system.
                 * <p>
                 * Call {@code AppDarkTheme.apply(UI.getCurrent())} to switch
                 * to dark mode. Call {@code AppThemeTokens.apply(ui)} first
                 * to establish the light mode base.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_theme tool.
                 */
                public final class %s {

                    private %s() {}

                    public static void apply(UI ui) {
                        Element style = ui.getElement().getStyle();
                        style.set("--app-surface", "#0f172a");
                        style.set("--app-surface-variant", "#1e293b");
                        style.set("--app-on-surface", "#f8fafc");
                        style.set("--app-on-surface-variant", "#94a3b8");
                        style.set("--app-outline", "#334155");
                        style.set("--app-outline-variant", "#475569");
                    }
                }
                """.formatted(className, className);
    }
}
