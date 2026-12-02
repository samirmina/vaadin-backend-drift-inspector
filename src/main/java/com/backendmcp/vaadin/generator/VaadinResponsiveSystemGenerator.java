package com.backendmcp.vaadin.generator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Generates responsive layout system for Vaadin applications.
 * <p>
 * Produces breakpoint-aware layouts using pure Java — no CSS media queries.
 * <ul>
 *   <li>{@code ResponsiveLayout} — breakpoint detection and switching</li>
 *   <li>{@code BreakpointAwareComponent} — show/hide per breakpoint</li>
 *   <li>{@code MobileFirstLayout} — mobile-first component wrapper</li>
 *   <li>Java-based breakpoint logic using {@code UI.getCurrent().getPage()}</li>
 * </ul>
 */
public final class VaadinResponsiveSystemGenerator {

    private VaadinResponsiveSystemGenerator() {}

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

    public static GenerationResult generate(Path vaadinRoot, Path outputDir) {
        List<String> generatedFiles = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        try {
            if (outputDir != null && !Files.exists(outputDir)) {
                Files.createDirectories(outputDir);
            }
            Path responsiveDir = outputDir != null
                    ? outputDir.resolve("responsive")
                    : Path.of("responsive");
            if (outputDir != null) {
                Files.createDirectories(responsiveDir);
            }

            String responsiveLayout = generateResponsiveLayout("ResponsiveLayout");
            Path rlFile = responsiveDir.resolve("ResponsiveLayout.java");
            writeFile(rlFile, responsiveLayout, generatedFiles);

            String breakpointAware = generateBreakpointAware("BreakpointAwareComponent");
            Path baFile = responsiveDir.resolve("BreakpointAwareComponent.java");
            writeFile(baFile, breakpointAware, generatedFiles);

            String mobileFirst = generateMobileFirst("MobileFirstLayout");
            Path mfFile = responsiveDir.resolve("MobileFirstLayout.java");
            writeFile(mfFile, mobileFirst, generatedFiles);

            String breakpointService = generateBreakpointService("BreakpointService");
            Path bsFile = responsiveDir.resolve("BreakpointService.java");
            writeFile(bsFile, breakpointService, generatedFiles);

        } catch (Exception e) {
            errors.add("Responsive system generation failed: " + e.getMessage());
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

    private static String generateResponsiveLayout(String className) {
        return """
                package com.backendmcp.vaadin.responsive;

                import com.backendmcp.vaadin.theme.AppComponentStyles;
                import com.vaadin.flow.component.Component;
                import com.vaadin.flow.component.UI;
                import com.vaadin.flow.component.html.Div;
                import com.vaadin.flow.component.orderedlayout.FlexComponent;
                import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.PageTitle;
                import com.vaadin.flow.router.Route;
                import com.vaadin.flow.server.WebBrowser;

                /**
                 * Responsive layout that adapts to breakpoints using pure Java.
                 * <p>
                 * Detects screen size via {@code UI.getCurrent().getPage()}
                 * and switches between mobile/desktop layouts automatically.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_responsive_system tool.
                 */
                @Route("responsive")
                @PageTitle("Responsive Layout")
                public class %s extends VerticalLayout {

                    public enum Breakpoint {
                        XS, SM, MD, LG, XL, XXL
                    }

                    private final BreakpointService breakpointService;
                    private final Div mobileContent;
                    private final Div desktopContent;
                    private final HorizontalLayout root;

                    public %s() {
                        breakpointService = new BreakpointService();
                        setWidthFull();
                        setHeightFull();
                        setPadding(false);
                        setSpacing(false);
                        AppComponentStyles.contentPage(this);

                        root = new HorizontalLayout();
                        root.setWidthFull();
                        root.setHeightFull();
                        root.setPadding(false);
                        root.setSpacing(false);
                        root.setAlignItems(FlexComponent.Alignment.STRETCH);

                        mobileContent = new Div();
                        mobileContent.setWidthFull();
                        mobileContent.getStyle()
                            .set("display", "block");

                        desktopContent = new Div();
                        desktopContent.setWidthFull();
                        desktopContent.getStyle()
                            .set("display", "none");

                        root.add(mobileContent, desktopContent);
                        add(root);

                        // Initial breakpoint detection
                        applyBreakpoint(breakpointService.currentBreakpoint());
                    }

                    public void setMobileContent(Component component) {
                        mobileContent.removeAll();
                        mobileContent.add(component);
                    }

                    public void setDesktopContent(Component component) {
                        desktopContent.removeAll();
                        desktopContent.add(component);
                    }

                    public void setContent(Component component) {
                        // Default: show on mobile, hide on desktop
                        setMobileContent(component);
                    }

                    private void applyBreakpoint(BreakpointService.BreakpointInfo info) {
                        boolean isMobile = info.width() < 768;
                        mobileContent.getStyle().set("display", isMobile ? "block" : "none");
                        desktopContent.getStyle().set("display", isMobile ? "none" : "block");

                        root.getStyle()
                            .set("flex-direction", isMobile ? "column" : "row");
                    }

                    /**
                     * Re-apply breakpoint on UI resize.
                     * Call this from a {@code @PageConfigured} listener or
                     * similar resize handler.
                     */
                    public void refreshBreakpoint() {
                        applyBreakpoint(breakpointService.currentBreakpoint());
                    }
                }
                """.formatted(className, className);
    }

    private static String generateBreakpointAware(String className) {
        return """
                package com.backendmcp.vaadin.responsive;

                import com.vaadin.flow.component.Component;
                import com.vaadin.flow.component.UI;
                import com.vaadin.flow.dom.Element;

                /**
                 * Wrapper that shows/hides child components based on breakpoint.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_responsive_system tool.
                 */
                public class %s extends com.vaadin.flow.component.orderedlayout.VerticalLayout {

                    public enum Visibility {
                        ALWAYS, MOBILE_ONLY, DESKTOP_ONLY, TABLET_ONLY
                    }

                    private final Component child;
                    private final Visibility visibility;

                    public %s(Component child, Visibility visibility) {
                        this.child = child;
                        this.visibility = visibility;
                        setWidthFull();
                        setPadding(false);
                        setSpacing(false);

                        updateVisibility(BreakpointService.current());
                        add(child);
                    }

                    private void updateVisibility(BreakpointService.BreakpointInfo info) {
                        boolean show = switch (visibility) {
                            case ALWAYS -> true;
                            case MOBILE_ONLY -> info.width() < 768;
                            case DESKTOP_ONLY -> info.width() >= 768;
                            case TABLET_ONLY -> info.width() >= 768 && info.width() < 1024;
                        };
                        getStyle().set("display", show ? "block" : "none");
                        child.getElement().getStyle().set("display", show ? "block" : "none");
                    }
                }
                """.formatted(className, className);
    }

    private static String generateMobileFirst(String className) {
        return """
                package com.backendmcp.vaadin.responsive;

                import com.vaadin.flow.component.Component;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;

                /**
                 * Mobile-first layout wrapper. Stacks content vertically on
                 * small screens, uses horizontal layout on larger screens.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_responsive_system tool.
                 */
                public class %s extends VerticalLayout {

                    private final VerticalLayout mobileStack;
                    private final com.vaadin.flow.component.orderedlayout.HorizontalLayout desktopRow;

                    public %s() {
                        setWidthFull();
                        setPadding(false);
                        setSpacing(false);

                        mobileStack = new VerticalLayout();
                        mobileStack.setWidthFull();
                        mobileStack.setPadding(false);
                        mobileStack.setSpacing(false);

                        desktopRow = new com.vaadin.flow.component.orderedlayout.HorizontalLayout();
                        desktopRow.setWidthFull();
                        desktopRow.setPadding(false);
                        desktopRow.setSpacing(false);
                        desktopRow.getStyle().set("display", "none");

                        add(mobileStack, desktopRow);
                        setFlexGrow(1, mobileStack);
                        setFlexGrow(1, desktopRow);
                    }

                    public void addMobile(Component component) {
                        mobileStack.add(component);
                    }

                    public void addDesktop(Component component) {
                        desktopRow.add(component);
                    }

                    public void addBoth(Component component) {
                        mobileStack.add(component);
                        desktopRow.add(component);
                    }

                    public void showMobile() {
                        mobileStack.getStyle().set("display", "flex");
                        desktopRow.getStyle().set("display", "none");
                    }

                    public void showDesktop() {
                        mobileStack.getStyle().set("display", "none");
                        desktopRow.getStyle().set("display", "flex");
                    }
                }
                """.formatted(className, className);
    }

    private static String generateBreakpointService(String className) {
        return """
                package com.backendmcp.vaadin.responsive;

                import com.vaadin.flow.component.UI;
                import com.vaadin.flow.server.WebBrowser;

                /**
                 * Breakpoint detection service using Vaadin's WebBrowser API.
                 * <p>
                 * Provides current screen width and breakpoint classification
                 * without requiring CSS media queries or JavaScript.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_responsive_system tool.
                 */
                public class %s {

                    public record BreakpointInfo(int width, int height, String name) {}

                    private static %s instance;

                    public static %s get() {
                        if (instance == null) {
                            instance = new %s();
                        }
                        return instance;
                    }

                    public static BreakpointInfo current() {
                        return get().currentBreakpoint();
                    }

                    private %s() {}

                    public BreakpointInfo currentBreakpoint() {
                        UI ui = UI.getCurrent();
                        if (ui == null) {
                            return new BreakpointInfo(1024, 768, "LG");
                        }
                        WebBrowser browser = ui.getPage().getWebBrowser();
                        int width = browser.getScreenWidth();
                        int height = browser.getScreenHeight();
                        String name = nameForWidth(width);
                        return new BreakpointInfo(width, height, name);
                    }

                    private static String nameForWidth(int width) {
                        if (width < 576) return "XS";
                        if (width < 768) return "SM";
                        if (width < 992) return "MD";
                        if (width < 1200) return "LG";
                        if (width < 1400) return "XL";
                        return "XXL";
                    }

                    public boolean isMobile() {
                        return currentBreakpoint().width() < 768;
                    }

                    public boolean isTablet() {
                        int w = currentBreakpoint().width();
                        return w >= 768 && w < 1024;
                    }

                    public boolean isDesktop() {
                        return currentBreakpoint().width() >= 1024;
                    }
                }
                """.formatted(className, className, className, className, className);
    }
}
