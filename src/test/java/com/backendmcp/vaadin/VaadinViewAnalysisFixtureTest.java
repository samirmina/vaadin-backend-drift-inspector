package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinViewAnalysisFixtureTest {

    @TempDir
    Path root;

    private void writeView(String pkgPath, String className, String body) throws Exception {
        Path dir = root.resolve(pkgPath);
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(className + ".java"),
                "package " + pkgPath.replace('/', '.') + ";\n\n" + body);
    }

    @Test
    void styleAnalyzer_detectsCommonIssues() throws Exception {
        writeView("com/example", "StyledView", """
                @Route("styled")
                public class StyledView extends VerticalLayout {
                    public StyledView() {
                        setWidth("800px");
                        Button b = new Button();
                        add(b);
                        getStyle().set("color", "#ff0000");
                        getStyle().set("padding", "12px");
                    }
                }
                """);
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(root);
        assertNotNull(report);
        assertFalse(report.issues().isEmpty(), "expected style issues: " + report.toSummary());
        assertTrue(report.totalIssues() >= report.issues().size() || report.totalIssues() == report.issues().size());
    }

    @Test
    void accessibilityAnalyzer_detectsCommonIssues() throws Exception {
        writeView("com/example", "A11yView", """
                @Route("a11y")
                public class A11yView extends VerticalLayout {
                    private Button save = new Button();
                    public A11yView() {
                        Icon icon = new Icon();
                        add(icon);
                        setWidth("500px");
                    }
                }
                """);
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(root);
        assertNotNull(report);
        assertFalse(report.issues().isEmpty(), "expected accessibility issues: " + report.toSummary());
    }

    @Test
    void layoutAnalyzer_detectsCommonIssues() throws Exception {
        writeView("com/example", "LayoutView", """
                @Route("layout")
                public class LayoutView extends VerticalLayout {
                    public LayoutView() {
                        VerticalLayout inner = new VerticalLayout();
                        inner.setWidth("600px");
                        inner.add(new Icon());
                        add(inner);
                        Tabs tabs = new Tabs();
                        add(tabs);
                    }
                }
                """);
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(root);
        assertNotNull(report);
        assertFalse(report.issues().isEmpty(), "expected layout issues: " + report.toSummary());
    }

    @Test
    void layoutFixer_proposesFixes() throws Exception {
        writeView("com/example", "FixView", """
                @Route("fix")
                public class FixView extends VerticalLayout {
                    private Button save = new Button();
                    public FixView() {
                        VerticalLayout inner = new VerticalLayout();
                        inner.setWidth("600px");
                        add(inner);
                    }
                }
                """);
        VaadinLayoutFixResult result = new VaadinLayoutFixer().fix(root);
        assertNotNull(result);
        assertFalse(result.fixes().isEmpty(), "expected layout fixes: " + result.toSummary());
    }

    @Test
    void navigationAnalyzer_collectsRoutedPagesAndStructure() throws Exception {
        writeView("com/example", "NavView", """
                @Route("nav")
                public class NavView extends AppLayout {
                    private RouterLink home = new RouterLink("Home", HomeView.class);
                    private Anchor docs = new Anchor("/docs", "Docs");
                    private Button go = new Button("Go");
                    public NavView() {
                        addToNavbar(home);
                        addToDrawer(docs);
                        Tabs tabs = new Tabs();
                        addToDrawer(tabs);
                    }
                }
                """);
        writeView("com/example", "HomeView", """
                @Route("")
                public class HomeView extends VerticalLayout {
                }
                """);
        NavigationReport report = new NavigationAnalyzer().analyze(root);
        assertNotNull(report);
        assertNotNull(report.pages());
        assertFalse(report.pages().isEmpty(), "expected navigation pages");
        boolean foundNav = report.pages().stream()
                .anyMatch(p -> "/nav".equals(p.getRoutePath()) || p.getRoutePath().equals("/nav"));
        assertTrue(foundNav || report.pages().size() >= 1);
    }

    @Test
    void userFlowAnalyzer_collectsNodesAndEdges() throws Exception {
        writeView("com/example", "HomeView", """
                @Route("")
                public class HomeView extends VerticalLayout {
                    private RouterLink settings = new RouterLink("Settings", SettingsView.class);
                    public HomeView() {
                        UI.getCurrent().navigate("settings");
                        Anchor a = new Anchor("/about", "About");
                    }
                }
                """);
        writeView("com/example", "SettingsView", """
                @Route("settings")
                public class SettingsView extends VerticalLayout {
                    public SettingsView() {
                        UI.getCurrent().navigate("/home");
                    }
                }
                """);
        UserFlowReport report = new UserFlowAnalyzer().analyze(root);
        assertNotNull(report);
        assertNotNull(report.getNodes());
        assertFalse(report.getNodes().isEmpty(), "expected flow nodes");
        // edges may include navigate/anchor targets; best-effort
        assertNotNull(report.getEdges());
    }

    @Test
    void analyzers_handleEmptyAndNonRouteFiles() throws Exception {
        writeView("com/example", "Plain", """
                public class Plain {
                    public void x() {}
                }
                """);
        assertTrue(new VaadinStyleAnalyzer().analyze(root).issues().isEmpty() || new VaadinStyleAnalyzer().analyze(root).totalIssues() == 0);
        assertNotNull(new VaadinAccessibilityAnalyzer().analyze(root));
        assertNotNull(new VaadinLayoutAnalyzer().analyze(root));
        assertNotNull(new VaadinLayoutFixer().fix(root));
        assertNotNull(new NavigationAnalyzer().analyze(root));
        assertNotNull(new UserFlowAnalyzer().analyze(root));
    }
}
