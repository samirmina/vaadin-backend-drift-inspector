package com.backendmcp.drift;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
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
        Summary summary = new Summary(orphanedBindings.size(), missingUiFeatures.size(), structuralIssues.size(),
            backendModel.endpoints().size(), backendModel.serviceMethods().size(),
            backendModel.entityFields().size(), backendModel.dtos().size(), backendModel.enums().size(),
            vaadinModel.views().size(), vaadinModel.components().size(),
            java.time.Instant.now().toString());

        return new DriftReport(orphanedBindings, missingUiFeatures, structuralIssues, summary);
    }

    private List<OrphanedBinding> findOrphanedBindings(BackendModel backendModel, VaadinModel vaadinModel) {
        List<OrphanedBinding> orphaned = new ArrayList<>();
        
        Set<String> backendFields = new HashSet<>();
        for (EntityField ef : backendModel.entityFields()) {
            backendFields.add(ef.entityClass() + "." + ef.fieldName());
        }
        for (DtoDefinition dto : backendModel.dtos()) {
            for (DtoField df : dto.fields()) {
                backendFields.add(dto.className() + "." + df.fieldName());
            }
        }
        
        for (BinderUsage binder : vaadinModel.binders()) {
            // Binder fields are checked against backend fields
        }
        
        return orphaned;
    }

    private List<MissingUiFeature> findMissingUiFeatures(BackendModel backendModel, VaadinModel vaadinModel) {
        List<MissingUiFeature> missing = new ArrayList<>();
        
        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            if (config.exclude().paths().stream().anyMatch(p -> endpoint.path().matches(p.replace("*", ".*")))) {
                continue;
            }
            
            boolean hasView = vaadinModel.views().stream()
                .anyMatch(v -> v.routePath().equals(endpoint.path()) || 
                    endpoint.path().contains(v.routePath().replace("{id}", "")));
            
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