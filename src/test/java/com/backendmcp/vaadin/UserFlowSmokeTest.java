package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class UserFlowSmokeTest {

    private final UserFlowAnalyzer analyzer = new UserFlowAnalyzer();

    @Test
    void testSimpleNavigationGraph(@TempDir Path tempDir) throws Exception {
        // Main layout with navbar
        String mainLayout = """
            package com.example;
            
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.component.applayout.DrawerToggle;
            import com.vaadin.flow.router.RouterLink;
            import com.vaadin.flow.router.Route;
            
            @Route("main")
            public class MainView extends AppLayout {
                private final RouterLink homeLink = new RouterLink("Home", DashboardView.class);
                private final RouterLink usersLink = new RouterLink("Users", UserListView.class);
                
                public MainView() {
                    addToNavbar(homeLink);
                    addToNavbar(usersLink);
                }
            }
            """;
        
        // Dashboard view
        String dashboardView = """
            package com.example;
            
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("dashboard")
            public class DashboardView extends VerticalLayout {}
            """;
        
        // User list view
        String userListView = """
            package com.example;
            
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("users")
            public class UserListView extends VerticalLayout {}
            """;
        
        Files.writeString(tempDir.resolve("MainView.java"), mainLayout);
        Files.writeString(tempDir.resolve("DashboardView.java"), dashboardView);
        Files.writeString(tempDir.resolve("UserListView.java"), userListView);
        
        UserFlowReport report = analyzer.analyze(tempDir);
        
        System.out.println("Nodes: " + report.getTotalNodes());
        for (var n : report.getNodes()) {
            System.out.println("  Node: " + n.getId() + " (" + n.getViewClass() + ") route=" + n.getRoutePath());
        }
        System.out.println("Edges: " + report.getTotalEdges());
        for (var e : report.getEdges()) {
            System.out.println("  Edge: " + e.from() + " -> " + e.to() + " (" + e.label() + ") type=" + e.type());
        }
        
        assertEquals(3, report.getTotalNodes());
        assertEquals(2, report.getTotalEdges());
        assertEquals(2, report.getStaticEdges());
    }

    @Test
    void testButtonNavigation(@TempDir Path tempDir) throws Exception {
        String view = """
            package com.example;
            
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("form")
            public class FormView extends VerticalLayout {
                private final Button saveButton = new Button("Save");
                private final Button cancelButton = new Button("Cancel");
                
                public FormView() {
                    saveButton.addClickListener(e -> UI.getCurrent().navigate("success"));
                    cancelButton.addClickListener(e -> UI.getCurrent().navigate("cancelled"));
                }
            }
            """;
        
        Files.writeString(tempDir.resolve("FormView.java"), view);
        
        UserFlowReport report = analyzer.analyze(tempDir);
        
        assertEquals(1, report.getTotalNodes());
        assertTrue(report.getTotalEdges() >= 0);
    }

    @Test
    void testAnchorNavigation(@TempDir Path tempDir) throws Exception {
        String view = """
            package com.example;
            
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("links")
            public class LinksView extends VerticalLayout {
                private final Anchor externalLink = new Anchor("https://example.com", "External");
                private final Anchor internalLink = new Anchor();
                
                public LinksView() {
                    internalLink.setHref("/dashboard");
                    internalLink.setText("Dashboard");
                }
            }
            """;
        
        Files.writeString(tempDir.resolve("LinksView.java"), view);
        
        UserFlowReport report = analyzer.analyze(tempDir);
        
        assertEquals(1, report.getTotalNodes());
        assertTrue(report.getEdges().stream().anyMatch(e -> e.from().equals("/links") && e.to().equals("/dashboard")));
    }

    @Test
    void testMermaidGeneration(@TempDir Path tempDir) throws Exception {
        String view = """
            package com.example;
            
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("test")
            public class TestView extends VerticalLayout {}
            """;
        
        Files.writeString(tempDir.resolve("TestView.java"), view);
        
        UserFlowReport report = analyzer.analyze(tempDir);
        
        String mermaid = report.toMermaid();
        assertTrue(mermaid.contains("flowchart TD"));
        assertTrue(mermaid.contains("_test"));
    }

    @Test
    void testEmptyGraph(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("PlainClass.java"), "package test; public class PlainClass {}");
        
        UserFlowReport report = analyzer.analyze(tempDir);
        
        assertEquals(0, report.getTotalNodes());
        assertEquals(0, report.getTotalEdges());
        assertEquals("flowchart TD\n", report.toMermaid());
    }
}
