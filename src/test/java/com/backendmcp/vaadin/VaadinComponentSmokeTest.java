package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VaadinComponentSmokeTest {

    private final VaadinAnalyzer analyzer = new VaadinAnalyzer();

    @Test
    void testAppLayoutDetection(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example;
            
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.component.applayout.DrawerToggle;
            import com.vaadin.flow.component.orderedlayout.FlexLayout;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.spring.annotation.SpringComponent;
            
            @Route("main")
            @SpringComponent
            public class MainView extends AppLayout {
                private final DrawerToggle drawerToggle = new DrawerToggle();
                private final FlexLayout drawer = new FlexLayout();
            }
            """;
        
        Path testFile = tempDir.resolve("MainView.java");
        Files.writeString(testFile, javaCode);
        
        VaadinModel model = analyzer.analyze(tempDir);
        
        assertEquals(1, model.views().size());
        assertTrue(model.views().get(0).viewClass().contains("MainView"));
        assertEquals("main", model.views().get(0).routePath());
    }

    @Test
    void testBinderAndGridDetection(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example;
            
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            import com.example.dto.UserDTO;
            
            @Route("users")
            public class UserListView extends VerticalLayout {
                private final Grid<UserDTO> grid = new Grid<>(UserDTO.class);
                private final Binder<UserDTO> binder = new Binder<>(UserDTO.class);
            }
            """;
        
        Path testFile = tempDir.resolve("UserListView.java");
        Files.writeString(testFile, javaCode);
        
        VaadinModel model = analyzer.analyze(tempDir);
        
        assertEquals(1, model.views().size());
        assertEquals(1, model.grids().size());
        assertEquals(1, model.binders().size());
        
        GridUsage grid = model.grids().get(0);
        assertEquals("UserDTO", grid.itemType());
        
        BinderUsage binder = model.binders().get(0);
        assertEquals("UserDTO", binder.beanType());
    }

    @Test
    void testBinderBindingDetection(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example;
            
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            import com.example.dto.UserDTO;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<UserDTO> binder = new Binder<>(UserDTO.class);
                private final TextField emailField = new TextField("Email");
                {
                    binder.bind(emailField, UserDTO::getEmail);
                }
            }
            """;
        
        Path testFile = tempDir.resolve("UserFormView.java");
        Files.writeString(testFile, javaCode);
        
        VaadinModel model = analyzer.analyze(tempDir);
        
        assertEquals(1, model.binders().size());
        BinderUsage binder = model.binders().get(0);
        
        assertFalse(binder.bindings().isEmpty());
    }

    @Test
    void testResponsiveLayoutDetection(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example;
            
            import com.vaadin.flow.component.orderedlayout.FlexLayout;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            
            @Route("responsive")
            public class ResponsiveView extends VerticalLayout {
                private final FlexLayout flex = new FlexLayout();
                private final HorizontalLayout horizontal = new HorizontalLayout();
                private final com.vaadin.flow.component.orderedlayout.OrderedLayout ordered = new VerticalLayout();
            }
            """;
        
        Path testFile = tempDir.resolve("ResponsiveView.java");
        Files.writeString(testFile, javaCode);
        
        NavigationAnalyzer navAnalyzer = new NavigationAnalyzer();
        NavigationReport report = navAnalyzer.analyze(tempDir);
        
        assertEquals(1, report.getTotalPages());
        assertTrue(report.getPages().get(0).hasResponsiveLayout());
    }

    @Test
    void testThemingDetection(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example;
            
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            
            @Route("themed")
            public class ThemedView extends VerticalLayout {
                public ThemedView() {
                    addThemeVariants(com.vaadin.flow.theme.lumo.LumoUtility.Margin.AUTO);
                    getElement().getThemeList().add("dark");
                }
            }
            """;
        
        Path testFile = tempDir.resolve("ThemedView.java");
        Files.writeString(testFile, javaCode);
        
        NavigationAnalyzer navAnalyzer = new NavigationAnalyzer();
        NavigationReport report = navAnalyzer.analyze(tempDir);
        
        assertEquals(1, report.getTotalPages());
    }
}
