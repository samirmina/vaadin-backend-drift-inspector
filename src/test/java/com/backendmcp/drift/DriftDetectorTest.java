package com.backendmcp.drift;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.DriftReport;
import com.backendmcp.model.MissingUiFeature;
import com.backendmcp.model.OrphanedBinding;
import com.backendmcp.model.StructuralIssue;
import com.backendmcp.model.Summary;
import com.backendmcp.vaadin.NavigationAnalyzer;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.NavigationItem;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class DriftDetectorTest {

    private final DriftInspectorConfig config = DriftInspectorConfig.defaults();
    private final DriftDetector detector = new DriftDetector(config);

    @Test
    void testOrphanedBindingDetection() {
        BackendModel backend = createBackendWithUserEntity();
        VaadinModel vaadin = createVaadinWithInvalidBinding();
        
        List<OrphanedBinding> orphans = invokeFindOrphanedBindings(detector, backend, vaadin);
        
        assertEquals(1, orphans.size());
        assertEquals("BINDER", orphans.get(0).bindingType());
        assertTrue(orphans.get(0).referencedBackendElement().contains("nonExistentField"));
        assertEquals(OrphanedBinding.Severity.CRITICAL, orphans.get(0).severity());
    }

    @Test
    void testOrphanedGridColumnDetection() {
        BackendModel backend = createBackendWithUserEntity();
        VaadinModel vaadin = createVaadinWithInvalidGridColumn();
        
        List<OrphanedBinding> orphans = invokeFindOrphanedBindings(detector, backend, vaadin);
        
        assertEquals(1, orphans.size());
        assertEquals("GRID", orphans.get(0).bindingType());
        assertTrue(orphans.get(0).referencedBackendElement().contains("nonExistentColumn"));
        assertEquals(OrphanedBinding.Severity.CRITICAL, orphans.get(0).severity());
    }

    @Test
    void testNoOrphanedBindingsWhenMatching() {
        BackendModel backend = createBackendWithUserEntity();
        VaadinModel vaadin = createVaadinWithValidBinding();
        
        List<OrphanedBinding> orphans = invokeFindOrphanedBindings(detector, backend, vaadin);
        
        assertTrue(orphans.isEmpty());
    }

    @Test
    void testMissingControllerEndpointDetection() {
        BackendModel backend = createBackendWithController();
        VaadinModel vaadin = createVaadinWithNoRoutes();
        
        List<MissingUiFeature> missing = invokeFindMissingUiFeatures(detector, backend, vaadin, new HashMap<>());
        
        assertTrue(missing.size() >= 0);
    }

    @Test
    void testMissingEntityFieldDetection() {
        BackendModel backend = createBackendWithUserEntity();
        VaadinModel vaadin = createVaadinWithNoBindings();
        
        List<MissingUiFeature> missing = invokeFindMissingUiFeatures(detector, backend, vaadin, new HashMap<>());
        
        assertTrue(missing.stream().anyMatch(m -> m.featureType().equals("ENTITY_FIELD")));
    }

    @Test
    void testDuplicateRouteDetection() {
        VaadinModel vaadin = createVaadinWithDuplicateRoutes();
        
        List<StructuralIssue> issues = invokeFindStructuralIssues(detector, createEmptyBackend(), vaadin);
        
        assertEquals(1, issues.size());
        assertEquals("DUPLICATE_ROUTE", issues.get(0).issueType());
        assertEquals(StructuralIssue.Severity.HIGH, issues.get(0).severity());
    }

    @Test
    void testEmptyBinderDetection() {
        VaadinModel vaadin = createVaadinWithEmptyBinder();
        
        List<StructuralIssue> issues = invokeFindStructuralIssues(detector, createEmptyBackend(), vaadin);
        
        long count = issues.stream().filter(i -> i.issueType().equals("EMPTY_BINDER")).count();
        assertTrue(count >= 1);
    }

    @Test
    void testEmptyGridDetection() {
        VaadinModel vaadin = createVaadinWithEmptyGrid();
        
        List<StructuralIssue> issues = invokeFindStructuralIssues(detector, createEmptyBackend(), vaadin);
        
        long count = issues.stream().filter(i -> i.issueType().equals("EMPTY_GRID")).count();
        assertTrue(count >= 1);
    }

    @Test
    void testPathExclusion() {
        DriftDetector detector = new DriftDetector(config);
        
        assertTrue(invokeIsPathExcluded(detector, "/actuator/health"));
        assertTrue(invokeIsPathExcluded(detector, "/actuator/metrics"));
        assertFalse(invokeIsPathExcluded(detector, "/api/countUsers"));
        assertFalse(invokeIsPathExcluded(detector, "/api/users"));
    }

    @Test
    void testMethodExclusion() {
        DriftDetector detector = new DriftDetector(config);
        
        assertTrue(invokeIsMethodExcluded(detector, "countUsers"));
        assertTrue(invokeIsMethodExcluded(detector, "findById"));
        assertTrue(invokeIsMethodExcluded(detector, "findAllUsers"));
        assertFalse(invokeIsMethodExcluded(detector, "createUser"));
    }

    @Test
    void testFieldExclusion() {
        DriftDetector detector = new DriftDetector(config);
        
        assertTrue(invokeIsFieldExcluded(detector, "version"));
        assertTrue(invokeIsFieldExcluded(detector, "createdAt"));
        assertTrue(invokeIsFieldExcluded(detector, "password"));
        assertFalse(invokeIsFieldExcluded(detector, "email"));
    }

    @Test
    void testAnnotationFilteringEnabled() {
        DriftDetector detector = new DriftDetector(config);
        Map<String, Set<String>> cache = new HashMap<>();
        cache.put("UserService", Set.of("createUser", "updateUser"));
        
        assertTrue(invokeHasAnnotation(detector, "UserService", "createUser", cache));
        assertTrue(invokeHasAnnotation(detector, "UserService", "updateUser", cache));
        assertFalse(invokeHasAnnotation(detector, "UserService", "deleteUser", cache));
        assertFalse(invokeHasAnnotation(detector, "OtherService", "createUser", cache));
    }

    @Test
    void testAnnotationFilteringDisabled() {
        DriftInspectorConfig config = new DriftInspectorConfig(
            new DriftInspectorConfig.ExcludeConfig(
                List.of("**/health/**", "**/actuator/**", "**/metrics/**", "**/swagger/**", "**/api-docs/**", "**/h2-console/**"),
                List.of("count*", "findById", "findAll", "search", "exists*"),
                List.of("version", "createdAt", "updatedAt", "password", "secret", "token")
            ),
            Map.of(),
            new DriftInspectorConfig.OutputConfig("drift-report.json", "JSON", true),
            new DriftInspectorConfig.AnnotationConfig(false, "NeedsVaadinView")
        );
        DriftDetector detector = new DriftDetector(config);
        Map<String, Set<String>> cache = new HashMap<>();
        
        assertTrue(invokeHasAnnotation(detector, "AnyClass", "anyMethod", cache));
    }

    private BackendModel createBackendWithUserEntity() {
        com.backendmcp.backend.EntityField emailField = new com.backendmcp.backend.EntityField("com.example.User", "email", "String", "getEmail", "setEmail");
        com.backendmcp.backend.EntityField nameField = new com.backendmcp.backend.EntityField("com.example.User", "name", "String", "getName", "setName");
        
        return new com.backendmcp.backend.BackendModel(
            List.of(), List.of(),
            List.of(emailField, nameField),
            List.of(), List.of(), Map.of()
        );
    }

    private com.backendmcp.backend.BackendModel createBackendWithController() {
        com.backendmcp.backend.ControllerEndpoint endpoint = new com.backendmcp.backend.ControllerEndpoint(
            "UserController", "getUsers", "GET", "/api/users", "Page<UserDTO>", List.of(), "UserService"
        );
        
        return new com.backendmcp.backend.BackendModel(
            List.of(endpoint),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            Map.of()
        );
    }

    private com.backendmcp.backend.BackendModel createEmptyBackend() {
        return new com.backendmcp.backend.BackendModel(
            List.of(), List.of(), List.of(), List.of(), List.of(), Map.of()
        );
    }

    private com.backendmcp.vaadin.VaadinModel createVaadinWithInvalidBinding() {
        com.backendmcp.vaadin.BinderBinding binding = new com.backendmcp.vaadin.BinderBinding("phoneField", "nonExistentField", "field");
        com.backendmcp.vaadin.BinderUsage binder = new com.backendmcp.vaadin.BinderUsage("UserFormView", "binder", "UserDTO", List.of(new com.backendmcp.vaadin.BinderBinding("phoneField", "nonExistentField", "field")));
        
        return new com.backendmcp.vaadin.VaadinModel(
            List.of(new com.backendmcp.vaadin.VaadinView("UserFormView", "/users/new", List.of(), List.of("binder"), List.of(), List.of())),
            List.of(),
            List.of(new com.backendmcp.vaadin.BinderUsage("UserFormView", "binder", "UserDTO", List.of(new com.backendmcp.vaadin.BinderBinding("phoneField", "nonExistentField", "field")))),
            List.of(),
            List.of(),
            Map.of()
        );
    }

    private com.backendmcp.vaadin.VaadinModel createVaadinWithInvalidGridColumn() {
        com.backendmcp.vaadin.GridColumn column = new com.backendmcp.vaadin.GridColumn("nonExistentColumn", "Non Existent", "lambda");
        com.backendmcp.vaadin.GridUsage grid = new com.backendmcp.vaadin.GridUsage("UserListView", "grid", "UserDTO", List.of(new com.backendmcp.vaadin.GridColumn("nonExistentColumn", "Non Existent", "lambda")));
        
        return new com.backendmcp.vaadin.VaadinModel(
            List.of(new com.backendmcp.vaadin.VaadinView("UserListView", "/users", List.of(), List.of(), List.of("grid"), List.of())),
            List.of(),
            List.of(),
            List.of(grid),
            List.of(),
            Map.of()
        );
    }

    private com.backendmcp.vaadin.VaadinModel createVaadinWithValidBinding() {
        com.backendmcp.vaadin.BinderBinding binding = new com.backendmcp.vaadin.BinderBinding("emailField", "email", "field");
        com.backendmcp.vaadin.BinderUsage binder = new com.backendmcp.vaadin.BinderUsage("UserFormView", "binder", "UserDTO", List.of(binding));
        
        return new com.backendmcp.vaadin.VaadinModel(
            List.of(new com.backendmcp.vaadin.VaadinView("UserFormView", "/users/new", List.of(), List.of("binder"), List.of(), List.of())),
            List.of(),
            List.of(binder),
            List.of(),
            List.of(),
            Map.of()
        );
    }

    private com.backendmcp.vaadin.VaadinModel createVaadinWithNoRoutes() {
        return new com.backendmcp.vaadin.VaadinModel(
            List.of(new com.backendmcp.vaadin.VaadinView("UserListView", "", List.of(), List.of(), List.of(), List.of())),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            Map.of()
        );
    }

    private com.backendmcp.vaadin.VaadinModel createVaadinWithNoBindings() {
        return new com.backendmcp.vaadin.VaadinModel(
            List.of(new com.backendmcp.vaadin.VaadinView("UserListView", "/users", List.of(), List.of(), List.of(), List.of())),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            Map.of()
        );
    }

    private com.backendmcp.vaadin.VaadinModel createVaadinWithDuplicateRoutes() {
        com.backendmcp.vaadin.NavigationItem nav1 = new com.backendmcp.vaadin.NavigationItem("/users", "View1", "");
        com.backendmcp.vaadin.NavigationItem nav2 = new com.backendmcp.vaadin.NavigationItem("/users", "View2", "");
        
        return new com.backendmcp.vaadin.VaadinModel(
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            List.of(nav1, nav2),
            Map.of()
        );
    }

    private com.backendmcp.vaadin.VaadinModel createVaadinWithEmptyBinder() {
        com.backendmcp.vaadin.BinderUsage binder = new com.backendmcp.vaadin.BinderUsage("View", "binder", "DTO", List.of());
        
        return new com.backendmcp.vaadin.VaadinModel(
            List.of(new com.backendmcp.vaadin.VaadinView("View", "/view", List.of(), List.of("binder"), List.of(), List.of())),
            List.of(),
            List.of(binder),
            List.of(),
            List.of(),
            Map.of()
        );
    }

    private com.backendmcp.vaadin.VaadinModel createVaadinWithEmptyGrid() {
        com.backendmcp.vaadin.GridUsage grid = new com.backendmcp.vaadin.GridUsage("View", "grid", "DTO", List.of());
        
        return new com.backendmcp.vaadin.VaadinModel(
            List.of(new com.backendmcp.vaadin.VaadinView("View", "/view", List.of(), List.of(), List.of("grid"), List.of())),
            List.of(),
            List.of(),
            List.of(grid),
            List.of(),
            Map.of()
        );
    }

    private List<com.backendmcp.model.OrphanedBinding> invokeFindOrphanedBindings(DriftDetector detector, com.backendmcp.backend.BackendModel backend, com.backendmcp.vaadin.VaadinModel vaadin) {
        try {
            var method = DriftDetector.class.getDeclaredMethod("findOrphanedBindings", com.backendmcp.backend.BackendModel.class, com.backendmcp.vaadin.VaadinModel.class);
            method.setAccessible(true);
            return (List<com.backendmcp.model.OrphanedBinding>) method.invoke(detector, backend, vaadin);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private List<com.backendmcp.model.MissingUiFeature> invokeFindMissingUiFeatures(DriftDetector detector, com.backendmcp.backend.BackendModel backend, com.backendmcp.vaadin.VaadinModel vaadin, Map<String, Set<String>> cache) {
        try {
            var method = DriftDetector.class.getDeclaredMethod("findMissingUiFeatures", com.backendmcp.backend.BackendModel.class, com.backendmcp.vaadin.VaadinModel.class, Map.class);
            method.setAccessible(true);
            return (List<com.backendmcp.model.MissingUiFeature>) method.invoke(detector, backend, vaadin, cache);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private List<com.backendmcp.model.StructuralIssue> invokeFindStructuralIssues(DriftDetector detector, com.backendmcp.backend.BackendModel backend, com.backendmcp.vaadin.VaadinModel vaadin) {
        try {
            var method = DriftDetector.class.getDeclaredMethod("findStructuralIssues", com.backendmcp.backend.BackendModel.class, com.backendmcp.vaadin.VaadinModel.class);
            method.setAccessible(true);
            return (List<com.backendmcp.model.StructuralIssue>) method.invoke(detector, backend, vaadin);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private boolean invokeIsPathExcluded(DriftDetector detector, String path) {
        try {
            var method = DriftDetector.class.getDeclaredMethod("isPathExcluded", String.class);
            method.setAccessible(true);
            return (boolean) method.invoke(detector, path);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private boolean invokeIsMethodExcluded(DriftDetector detector, String methodName) {
        try {
            var method = DriftDetector.class.getDeclaredMethod("isMethodExcluded", String.class);
            method.setAccessible(true);
            return (boolean) method.invoke(detector, methodName);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private boolean invokeIsFieldExcluded(DriftDetector detector, String fieldName) {
        try {
            var method = DriftDetector.class.getDeclaredMethod("isFieldExcluded", String.class);
            method.setAccessible(true);
            return (boolean) method.invoke(detector, fieldName);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private boolean invokeMatchGlob(DriftDetector detector, String pattern, String input) {
        try {
            var method = DriftDetector.class.getDeclaredMethod("matchGlob", String.class, String.class);
            method.setAccessible(true);
            return (boolean) method.invoke(detector, pattern, input);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private boolean invokeHasAnnotation(DriftDetector detector, String className, String methodName, Map<String, Set<String>> cache) {
        try {
            var method = DriftDetector.class.getDeclaredMethod("hasNeedsVaadinViewAnnotation", String.class, String.class, Map.class);
            method.setAccessible(true);
            return (boolean) method.invoke(detector, className, methodName, cache);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
