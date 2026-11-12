package com.backendmcp.drift;

import com.backendmcp.analysis.OpenApiAnalyzer;
import com.backendmcp.analysis.OpenApiDriftAnalyzer;
import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.DtoDefinition;
import com.backendmcp.backend.DtoField;
import com.backendmcp.backend.EntityField;
import com.backendmcp.security.SecurityAuthzDrift;
import com.backendmcp.security.SecurityAuthzDriftAnalyzer;
import com.backendmcp.security.SecurityAuthzDriftReport;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import com.backendmcp.vaadin.BinderUsage;
import com.backendmcp.vaadin.BinderBinding;
import com.backendmcp.vaadin.GridUsage;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.*;

import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class DriftDetector {

    private final DriftInspectorConfig config;

    public DriftDetector(DriftInspectorConfig config) {
        this.config = config;
    }

    public DriftReport detect(Path backendRoot, Path vaadinRoot) {
        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendRoot);
        BackendModel backendModel = backendAnalyzer.analyze(backendRoot);
        
        VaadinAnalyzer vaadinAnalyzer = new VaadinAnalyzer();
        VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinRoot);

        List<OrphanedBinding> orphanedBindings = findOrphanedBindings(backendModel, vaadinModel);
        List<MissingUiFeature> missingUiFeatures = findMissingUiFeatures(backendModel, vaadinModel);
        List<StructuralIssue> structuralIssues = findStructuralIssues(backendModel, vaadinModel);
        
        // Security AuthZ Drift Analysis
        SecurityAuthzDriftAnalyzer authzAnalyzer = new SecurityAuthzDriftAnalyzer();
        List<SecurityAuthzDrift> securityDrifts = authzAnalyzer.analyze(backendModel, vaadinModel);
        SecurityAuthzDriftReport securityReport = new SecurityAuthzDriftReport(securityDrifts);
        
        // OpenAPI Drift Analysis
        OpenApiAnalyzer openApiAnalyzer = new OpenApiAnalyzer();
        OpenApiSpec openApiSpec = openApiAnalyzer.analyze(backendRoot, vaadinRoot);
        OpenApiDriftAnalyzer openApiDriftAnalyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> openApiDrifts = openApiDriftAnalyzer.analyze(backendModel, openApiSpec, vaadinModel);
        OpenApiDriftReport openApiDriftReport = OpenApiDriftReport.fromDrifts(openApiDrifts);

        Summary summary = new Summary(
            orphanedBindings.size(), missingUiFeatures.size(), structuralIssues.size(), securityDrifts.size(),
            openApiDrifts.size(),
            backendModel.endpoints().size(), backendModel.serviceMethods().size(),
            backendModel.entityFields().size(), backendModel.dtos().size(), backendModel.enums().size(),
            vaadinModel.views().size(), vaadinModel.components().size(),
            java.time.Instant.now().toString()
        );

        return new DriftReport(orphanedBindings, missingUiFeatures, structuralIssues, securityDrifts, securityReport, openApiDrifts, openApiDriftReport, summary);
    }

    private List<OrphanedBinding> findOrphanedBindings(BackendModel backendModel, VaadinModel vaadinModel) {
        List<OrphanedBinding> orphaned = new ArrayList<>();
        
        // Build map of backend type -> set of field names (both FQN and simple name)
        Map<String, Set<String>> backendFieldsByType = new HashMap<>();
        
        // Add entity fields
        for (EntityField ef : backendModel.entityFields()) {
            backendFieldsByType.computeIfAbsent(ef.entityClass(), k -> new HashSet<>()).add(ef.fieldName());
            // Also index by simple name
            String simple = extractSimpleName(ef.entityClass());
            backendFieldsByType.computeIfAbsent(simple, k -> new HashSet<>()).add(ef.fieldName());
        }
        // Add DTO fields
        for (DtoDefinition dto : backendModel.dtos()) {
            Set<String> fields = backendFieldsByType.computeIfAbsent(dto.className(), k -> new HashSet<>());
            for (DtoField df : dto.fields()) {
                fields.add(df.fieldName());
            }
            // Also index by simple name
            String simple = extractSimpleName(dto.className());
            Set<String> simpleFields = backendFieldsByType.computeIfAbsent(simple, k -> new HashSet<>());
            for (DtoField df : dto.fields()) {
                simpleFields.add(df.fieldName());
            }
        }
        
        // Check each binder
        for (BinderUsage binder : vaadinModel.binders()) {
            String beanType = binder.beanType();
            
            // Extract simple class name if it's fully qualified
            String simpleBeanType = extractSimpleName(beanType);
            
            Set<String> backendFields = backendFieldsByType.get(beanType);
            if (backendFields == null) {
                backendFields = backendFieldsByType.get(simpleBeanType);
            }
            
            if (backendFields != null) {
                for (BinderBinding binding : binder.bindings()) {
                    String fieldName = binding.fieldName();
                    if (!fieldName.isEmpty() && !backendFields.contains(fieldName)) {
                        orphaned.add(new OrphanedBinding(
                            binder.viewClass() + "." + binder.binderFieldName(),
                            "BINDER",
                            fieldName,
                            "WARNING"
                        ));
                    }
                }
            }
        }
        
        return orphaned;
    }

    String extractSimpleName(String className) {
        if (className == null) {
            return null;
        }
        int lastDot = className.lastIndexOf(".");
        if (lastDot >= 0) {
            return className.substring(lastDot + 1);
        }
        return className;
    }

    private List<MissingUiFeature> findMissingUiFeatures(BackendModel backendModel, VaadinModel vaadinModel) {
        List<MissingUiFeature> missing = new ArrayList<>();
        
        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            // Path exclusions
            if (config.exclude.paths.stream().anyMatch(p -> endpoint.path().matches(p.replace("*", ".*")))) {
                continue;
            }
            
            // Method exclusions
            if (config.exclude.methods.stream().anyMatch(m -> endpoint.methodName().matches(m.replace("*", ".*")))) {
                continue;
            }
            
            // Check if endpoint has path variables (e.g., /{id})
            boolean hasPathVariable = endpoint.path().matches(".*\\{[^}]+\\}.*");
            
            // Normalize endpoint path by removing path variable suffixes (e.g., /{id})
            String normalizedPath = endpoint.path().replaceAll("/\\{[^}]+\\}", "");
            
            boolean hasView = vaadinModel.views().stream()
                .anyMatch(v -> matchesView(endpoint, v, hasPathVariable, normalizedPath));
            
            if (!hasView) {
                missing.add(new MissingUiFeature(
                    endpoint.controllerClass(),
                    endpoint.methodName(),
                    endpoint.httpMethod() + " " + endpoint.path(),
                    endpoint.returnType()
                ));
            }
        }
        
        return missing;
    }

    boolean matchesView(ControllerEndpoint endpoint, VaadinView view, boolean hasPathVariable, String normalizedPath) {
        // Exact match on full path
        if (view.routePath().equals(endpoint.path())) {
            return true;
        }
        // Match normalized path suffix only for endpoints WITHOUT path variables
        if (!hasPathVariable) {
            if (normalizedPath.endsWith(view.routePath())) {
                return true;
            }
        }
        return false;
    }

    private List<StructuralIssue> findStructuralIssues(BackendModel backendModel, VaadinModel vaadinModel) {
        List<StructuralIssue> issues = new ArrayList<>();
        
        for (VaadinView view : vaadinModel.views()) {
            for (String binderField : view.binderFields()) {
                // Check if binder field has corresponding backend field
            }
        }
        
        for (GridUsage grid : vaadinModel.grids()) {
            if (grid.columns().isEmpty()) {
                issues.add(new StructuralIssue(
                    StructuralIssueType.EMPTY_GRID,
                    grid.viewClass(),
                    "Grid " + grid.gridFieldName() + " has no columns defined"
                ));
            }
        }
        
        return issues;
    }
}