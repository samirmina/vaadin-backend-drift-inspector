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

public class DriftDetector {

    private final DriftInspectorConfig config;
    private final JavaParser parser;

    public DriftDetector(DriftInspectorConfig config) {
        this.config = config != null ? config : DriftInspectorConfig.defaults();
        this.parser = new JavaParser();
    }

    public DriftReport detect(Path backendRoot, Path vaadinRoot) {
        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendRoot);
        BackendModel backendModel = backendAnalyzer.analyze(backendRoot);

        VaadinAnalyzer vaadinAnalyzer = new VaadinAnalyzer();
        VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinRoot);

        NavigationAnalyzer navigationAnalyzer = new NavigationAnalyzer();
        NavigationReport navigationReport = navigationAnalyzer.analyze(vaadinRoot);

        // Build annotation cache for filtering
        Map<String, Set<String>> classMethodAnnotations = buildAnnotationCache(backendRoot, vaadinRoot);

        List<OrphanedBinding> orphaned = findOrphanedBindings(backendModel, vaadinModel);
        List<MissingUiFeature> missing = findMissingUiFeatures(backendModel, vaadinModel, classMethodAnnotations);
        List<StructuralIssue> issues = findStructuralIssues(backendModel, vaadinModel);
        Summary summary = buildSummary(orphaned, missing, issues, navigationReport);

        return new DriftReport(orphaned, missing, issues, navigationReport, summary);
    }

    private Map<String, Set<String>> buildAnnotationCache(Path backendRoot, Path vaadinRoot) {
        Map<String, Set<String>> cache = new HashMap<>();
        
        // Scan both backend and vaadin for @NeedsVaadinView
        List<Path> roots = List.of(backendRoot, vaadinRoot);
        
        for (Path root : roots) {
            try {
                Files.walk(root)
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .forEach(file -> {
                        try {
                            CompilationUnit cu = parser.parse(file).getResult().orElse(null);
                            if (cu == null) return;
                            
                            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                                String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                                
                                // Check class-level annotation
                                boolean classHasAnnotation = clazz.getAnnotations().stream()
                                    .anyMatch(a -> a.getNameAsString().equals("NeedsVaadinView"));
                                
                                // Check method-level annotations
                                for (MethodDeclaration method : clazz.getMethods()) {
                                    boolean methodHasAnnotation = method.getAnnotations().stream()
                                        .anyMatch(a -> a.getNameAsString().equals("NeedsVaadinView"));
                                    
                                    if (classHasAnnotation || methodHasAnnotation) {
                                        cache.computeIfAbsent(className, k -> new HashSet<>())
                                             .add(method.getNameAsString());
                                    }
                                }
                            });
                        } catch (IOException e) {
                            // Skip
                        }
                    });
            } catch (IOException e) {
                // Skip
            }
        }
        
        return cache;
    }

    private List<OrphanedBinding> findOrphanedBindings(BackendModel backend, VaadinModel vaadin) {
        List<OrphanedBinding> orphans = new ArrayList<>();

        Set<String> entityFields = backend.entityFields().stream()
            .map(f -> f.entityClass() + "." + f.fieldName())
            .collect(Collectors.toSet());

        Set<String> entityGetters = backend.entityFields().stream()
            .map(f -> f.entityClass() + "." + f.getterName())
            .collect(Collectors.toSet());

        Set<String> dtoFields = new HashSet<>();
        for (var dto : backend.dtos()) {
            for (var field : dto.fields()) {
                dtoFields.add(dto.className() + "." + field.name());
            }
        }

        for (var binder : vaadin.binders()) {
            for (var binding : binder.bindings()) {
                String beanProperty = binding.beanProperty();
                if (beanProperty.isEmpty()) continue;

                if (isFieldExcluded(beanProperty)) continue;

                boolean found = entityFields.stream().anyMatch(f -> f.endsWith("." + beanProperty)) ||
                               entityGetters.stream().anyMatch(g -> g.endsWith("." + beanProperty)) ||
                               dtoFields.stream().anyMatch(f -> f.endsWith("." + beanProperty));

                if (!found) {
                    orphans.add(new OrphanedBinding(
                        binder.viewClass(),
                        "BINDER",
                        binder.beanType() + "." + beanProperty,
                        "Backend entity/DTO has no field '" + beanProperty + "'",
                        OrphanedBinding.Severity.CRITICAL
                    ));
                }
            }
        }

        for (var grid : vaadin.grids()) {
            for (var column : grid.columns()) {
                String property = column.propertyName();
                if (property.isEmpty()) continue;

                if (isFieldExcluded(property)) continue;

                boolean found = entityFields.stream().anyMatch(f -> f.endsWith("." + property)) ||
                               entityGetters.stream().anyMatch(g -> g.endsWith("." + property));

                if (!found) {
                    orphans.add(new OrphanedBinding(
                        grid.viewClass(),
                        "GRID",
                        grid.itemType() + "." + property,
                        "Backend entity has no field/getter '" + property + "'",
                        OrphanedBinding.Severity.CRITICAL
                    ));
                }
            }
        }

        return orphans;
    }

    private List<MissingUiFeature> findMissingUiFeatures(BackendModel backend, VaadinModel vaadin, Map<String, Set<String>> annotationCache) {
        List<MissingUiFeature> missing = new ArrayList<>();

        // Check service methods not used in any view
        Set<String> usedServiceSimpleNames = vaadin.views().stream()
            .flatMap(v -> v.injectedServices().stream())
            .map(this::getSimpleClassName)
            .collect(Collectors.toSet());

        for (var service : backend.serviceMethods()) {
            if (isMethodExcluded(service.methodName())) continue;
            if (config.annotation().enabled() && !hasNeedsVaadinViewAnnotation(service.serviceClass(), service.methodName(), annotationCache)) continue;

            String serviceSimpleName = getSimpleClassName(service.serviceClass());
            if (!usedServiceSimpleNames.contains(serviceSimpleName)) {
                missing.add(new MissingUiFeature(
                    service.serviceClass(),
                    "SERVICE_METHOD",
                    "Service method '" + service.methodName() + "' not used in any Vaadin view",
                    "Create @Route view injecting " + service.serviceClass(),
                    MissingUiFeature.Priority.MEDIUM
                ));
            }
        }

        // Check controller endpoints not represented in UI
        Set<String> viewRoutes = vaadin.navigation().stream()
            .map(n -> n.route())
            .filter(r -> !r.isEmpty())
            .collect(Collectors.toSet());

        for (var endpoint : backend.endpoints()) {
            if (isPathExcluded(endpoint.path())) continue;
            if (config.annotation().enabled() && !hasNeedsVaadinViewAnnotation(endpoint.controllerClass(), endpoint.methodName(), annotationCache)) continue;

            if (!viewRoutes.contains(endpoint.path())) {
                missing.add(new MissingUiFeature(
                    endpoint.controllerClass(),
                    "CONTROLLER_ENDPOINT",
                    endpoint.httpMethod() + " " + endpoint.path() + " has no Vaadin @Route",
                    "Create view at route matching " + endpoint.path(),
                    MissingUiFeature.Priority.HIGH
                ));
            }
        }

        // Check entity fields not bound in any Binder/Grid
        Set<String> boundFields = new HashSet<>();
        vaadin.binders().forEach(b -> b.bindings().forEach(bind -> boundFields.add(bind.beanProperty())));
        vaadin.grids().forEach(g -> g.columns().forEach(c -> boundFields.add(c.propertyName())));

        for (var entity : backend.entityFields()) {
            if (isFieldExcluded(entity.fieldName())) continue;

            if (!boundFields.contains(entity.fieldName()) && !boundFields.contains(entity.getterName())) {
                missing.add(new MissingUiFeature(
                    entity.entityClass(),
                    "ENTITY_FIELD",
                    "Entity field '" + entity.fieldName() + "' not bound in any Binder or Grid",
                    "Add binder.bind(field) or grid.addColumn(Entity::get" + entity.fieldName() + ")",
                    MissingUiFeature.Priority.MEDIUM
                ));
            }
        }

        return missing;
    }

    private boolean hasNeedsVaadinViewAnnotation(String className, String methodName, Map<String, Set<String>> annotationCache) {
        if (!config.annotation().enabled()) return true;
        
        Set<String> annotatedMethods = annotationCache.get(className);
        if (annotatedMethods == null) return false;
        
        return annotatedMethods.contains(methodName);
    }

    private String getSimpleClassName(String fullyQualifiedName) {
        if (fullyQualifiedName == null) return "";
        int lastDot = fullyQualifiedName.lastIndexOf('.');
        return lastDot >= 0 ? fullyQualifiedName.substring(lastDot + 1) : fullyQualifiedName;
    }

    private boolean isPathExcluded(String path) {
        if (path == null) return false;
        return config.exclude().paths().stream()
            .anyMatch(pattern -> matchGlob(pattern, path));
    }

    private boolean isMethodExcluded(String methodName) {
        if (methodName == null) return false;
        return config.exclude().methods().stream()
            .anyMatch(pattern -> matchGlob(pattern, methodName));
    }

    private boolean isFieldExcluded(String fieldName) {
        if (fieldName == null) return false;
        return config.exclude().fields().stream()
            .anyMatch(pattern -> matchGlob(pattern, fieldName));
    }

    private boolean matchGlob(String pattern, String input) {
        if (pattern == null || input == null) return false;
        String regex = pattern.replace(".", "\\.").replace("*", ".*").replace("?", ".");
        return input.matches(regex);
    }

    private List<StructuralIssue> findStructuralIssues(BackendModel backend, VaadinModel vaadin) {
        List<StructuralIssue> issues = new ArrayList<>();

        // Views with no navigation entry (orphaned routes)
        for (var view : vaadin.views()) {
            boolean hasNav = vaadin.navigation().stream()
                .anyMatch(n -> n.viewClass().equals(view.viewClass()) && !n.route().isEmpty());
            if (!hasNav && !view.routePath().isEmpty()) {
                issues.add(new StructuralIssue(
                    view.viewClass(),
                    "ORPHANED_ROUTE",
                    "Route '" + view.routePath() + "' has no navigation entry",
                    "Add to MainLayout or AppLayout navigation",
                    StructuralIssue.Severity.LOW
                ));
            }
        }

        // Duplicate route paths
        Map<String, List<String>> routeToViews = vaadin.navigation().stream()
            .filter(n -> !n.route().isEmpty())
            .collect(Collectors.groupingBy(NavigationItem::route, Collectors.mapping(NavigationItem::viewClass, Collectors.toList())));
        routeToViews.forEach((route, views) -> {
            if (views.size() > 1) {
                issues.add(new StructuralIssue(
                    "multiple",
                    "DUPLICATE_ROUTE",
                    "Route '" + route + "' mapped to multiple views: " + views,
                    "Ensure unique @Route values",
                    StructuralIssue.Severity.HIGH
                ));
            }
        });

        // Empty binders
        for (var binder : vaadin.binders()) {
            if (binder.bindings().isEmpty()) {
                issues.add(new StructuralIssue(
                    binder.viewClass(),
                    "EMPTY_BINDER",
                    "Binder '" + binder.binderFieldName() + "' has no field bindings",
                    "Add binder.bind() calls or remove unused binder",
                    StructuralIssue.Severity.MEDIUM
                ));
            }
        }

        // Empty grids
        for (var grid : vaadin.grids()) {
            if (grid.columns().isEmpty()) {
                issues.add(new StructuralIssue(
                    grid.viewClass(),
                    "EMPTY_GRID",
                    "Grid '" + grid.gridFieldName() + "' has no columns",
                    "Add grid.addColumn() calls or remove unused grid",
                    StructuralIssue.Severity.MEDIUM
                ));
            }
        }

        return issues;
    }

    private Summary buildSummary(List<OrphanedBinding> orphaned, List<MissingUiFeature> missing, List<StructuralIssue> issues, NavigationReport navigationReport) {
        return new Summary(
            orphaned.size(),
            missing.size(),
            issues.size(),
            navigationReport.getTotalPages(),
            (int) navigationReport.getPagesWithNavigation(),
            (int) navigationReport.getPagesWithProfessionalLayout(),
            (int) navigationReport.getPagesWithResponsiveLayout(),
            (int) navigationReport.getPagesWithTheming(),
            navigationReport.getTotalInteractiveElements(),
            navigationReport.getTotalNavigationComponents(),
            Instant.now().toString()
        );
    }
}
