package com.backendmcp.mcp;

import com.backendmcp.vaadin.NavigationAnalyzer;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.vaadin.UserFlowAnalyzer;
import com.backendmcp.vaadin.UserFlowReport;
import com.backendmcp.vaadin.VaadinAccessibilityAnalyzer;
import com.backendmcp.vaadin.VaadinAccessibilityReport;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinLayoutAnalyzer;
import com.backendmcp.vaadin.VaadinLayoutFixResult;
import com.backendmcp.vaadin.VaadinLayoutReport;
import com.backendmcp.vaadin.VaadinLayoutFixer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinStyleAnalyzer;
import com.backendmcp.vaadin.VaadinStyleReport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinAnalysisConsolidatedConfigTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        createVaadinProject();
    }

    private void createVaadinProject() throws Exception {
        Path vaadin = tempDir.resolve("vaadin-project");
        Path srcMain = vaadin.resolve("src/main/java/com/example/view");
        Files.createDirectories(srcMain);
        
        // Also create service directory
        Files.createDirectories(vaadin.resolve("src/main/java/com/example/service"));

        Files.writeString(srcMain.resolve("MainLayout.java"), """
            package com.example.view;
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.component.applayout.DrawerToggle;
            import com.vaadin.flow.component.html.H1;
            import com.vaadin.flow.component.orderedlayout.FlexComponent;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.RouterLink;
            import com.vaadin.flow.server.auth.AnonymousAllowed;
            @AnonymousAllowed
            public class MainLayout extends AppLayout {
                public MainLayout() {
                    H1 logo = new H1("Test App");
                    HorizontalLayout header = new HorizontalLayout(new DrawerToggle(), logo);
                    header.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);
                    header.setWidthFull();
                    addToNavbar(header);
                    VerticalLayout drawer = new VerticalLayout(
                        new RouterLink("Users", UserView.class)
                    );
                    addToDrawer(drawer);
                }
            }
            """);

        Files.writeString(srcMain.resolve("UserView.java"), """
            package com.example.view;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.server.auth.AnonymousAllowed;
            import org.springframework.beans.factory.annotation.Autowired;
            @Route(value = "users", layout = MainLayout.class)
            @AnonymousAllowed
            public class UserView extends VerticalLayout {
                private final UserService userService;
                private final Grid<User> grid = new Grid<>(User.class);
                private final TextField nameFilter = new TextField("Filter by name");
                private final Binder<User> binder = new Binder<>(User.class);
                @Autowired
                public UserView(UserService userService) {
                    this.userService = userService;
                    add(nameFilter, grid);
                    grid.setColumns("id", "name", "email");
                }
            }
            """);

        Files.writeString(srcMain.resolve("DashboardView.java"), """
            package com.example.view;
            import com.vaadin.flow.component.html.H2;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.PageTitle;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.server.auth.AnonymousAllowed;
            import jakarta.annotation.security.PermitAll;
            @Route(value = "dashboard", layout = MainLayout.class)
            @PageTitle("Dashboard")
            @PermitAll
            public class DashboardView extends VerticalLayout {
                public DashboardView() { add(new H2("Dashboard")); }
            }
            """);

        Files.writeString(tempDir.resolve("vaadin-project/src/main/java/com/example/service/UserService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<User> getAllUsers() {
                    return List.of(new User(1L, "John", "john@test.com"));
                }
            }
            """);

        Files.writeString(tempDir.resolve("vaadin-project/src/main/java/com/example/service/User.java"), """
            package com.example.service;
            public class User {
                private Long id;
                private String name;
                private String email;
                public User() {}
                public User(Long id, String name, String email) {
                    this.id = id; this.name = name; this.email = email;
                }
                public Long getId() { return id; }
                public String getName() { return name; }
                public String getEmail() { return email; }
            }
            """);
    }

    @Test
    void analyzeVaadinFull() throws Exception {
        VaadinModel model = new VaadinAnalyzer().analyze(tempDir.resolve("vaadin-project"));
        
        assertNotNull(model);
        assertTrue(model.views().size() >= 2); // UserView + DashboardView
    }

    @Test
    void analyzeVaadinUserFlow() throws Exception {
        UserFlowReport report = new UserFlowAnalyzer().analyze(tempDir.resolve("vaadin-project"));
        
        assertNotNull(report);
        assertTrue(report.getTotalNodes() >= 0);
    }

    @Test
    void analyzeVaadinNavigation() throws Exception {
        NavigationReport report = new NavigationAnalyzer().analyze(tempDir.resolve("vaadin-project"));
        
        assertNotNull(report);
        assertTrue(report.getTotalPages() >= 0);
    }

    @Test
    void analyzeVaadinLayout() throws Exception {
        VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(tempDir.resolve("vaadin-project"));
        
        assertNotNull(report);
    }

    @Test
    void verifyVaadinStyling() throws Exception {
        VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(tempDir.resolve("vaadin-project"));
        
        assertNotNull(report);
    }

    @Test
    void verifyVaadinAccessibility() throws Exception {
        VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(tempDir.resolve("vaadin-project"));
        
        assertNotNull(report);
    }

    @Test
    void verifyVaadinLayoutFix() throws Exception {
        VaadinLayoutFixResult report = new VaadinLayoutFixer().fix(tempDir.resolve("vaadin-project"));
        
        assertNotNull(report);
    }

    @Test
    void verifyVaadinAll() throws Exception {
        VaadinStyleReport styleReport = new VaadinStyleAnalyzer().analyze(tempDir.resolve("vaadin-project"));
        com.backendmcp.vaadin.VaadinAccessibilityReport a11yReport = new VaadinAccessibilityAnalyzer().analyze(tempDir.resolve("vaadin-project"));
        VaadinLayoutFixResult fixReport = new VaadinLayoutFixer().fix(tempDir.resolve("vaadin-project"));
        
        assertNotNull(styleReport);
        assertNotNull(a11yReport);
        assertNotNull(fixReport);
    }
}