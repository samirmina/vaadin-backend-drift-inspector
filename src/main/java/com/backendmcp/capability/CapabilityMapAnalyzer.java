package com.backendmcp.capability;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
import com.backendmcp.backend.EntityField;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;

import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class CapabilityMapAnalyzer {

    private final BackendAnalyzer backendAnalyzer;
    private final VaadinAnalyzer vaadinAnalyzer;

    public CapabilityMapAnalyzer(Path backendRoot, Path vaadinRoot) {
        this.backendAnalyzer = new BackendAnalyzer(backendRoot);
        this.vaadinAnalyzer = new VaadinAnalyzer();
    }

    public CapabilityMapReport analyze(Path backendRoot, Path vaadinRoot) {
        BackendModel backendModel = backendAnalyzer.analyze(backendRoot);
        VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinRoot);

        List<C4Container> containers = new ArrayList<>();
        List<C4Component> components = new ArrayList<>();
        List<C4Relationship> relationships = new ArrayList<>();

        containers.add(new C4Container("web", "Web Application", "Vaadin Frontend", "User-facing web UI"));
        containers.add(new C4Container("api", "REST API", "Spring Boot", "Backend REST endpoints"));
        containers.add(new C4Container("service", "Service Layer", "Spring Services", "Business logic"));
        containers.add(new C4Container("db", "Database", "PostgreSQL", "Persistent storage"));

        Map<String, C4Component> viewComponents = new HashMap<>();
        for (VaadinView view : vaadinModel.views()) {
            String compId = "view_" + sanitizeId(view.viewClass());
            C4Component comp = new C4Component(compId, view.viewClass(), "Vaadin View", 
                "Route: " + view.routePath(), "web");
            components.add(comp);
            viewComponents.put(view.viewClass(), comp);
        }

        Map<String, C4Component> controllerComponents = new HashMap<>();
        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            String compId = "ctrl_" + sanitizeId(endpoint.controllerClass());
            C4Component comp = controllerComponents.computeIfAbsent(compId, 
                k -> new C4Component(compId, endpoint.controllerClass(), "REST Controller", 
                    endpoint.httpMethod() + " " + endpoint.path(), "api"));
            components.add(comp);
        }

        Map<String, C4Component> serviceComponents = new HashMap<>();
        for (ServiceMethod service : backendModel.serviceMethods()) {
            String compId = "svc_" + sanitizeId(service.serviceClass());
            C4Component comp = serviceComponents.computeIfAbsent(compId,
                k -> new C4Component(compId, service.serviceClass(), "Service", 
                    service.methodName() + "()", "service"));
            components.add(comp);
        }

        Map<String, C4Component> entityComponents = new HashMap<>();
        for (EntityField entity : backendModel.entityFields()) {
            String compId = "ent_" + sanitizeId(entity.entityClass());
            C4Component comp = entityComponents.computeIfAbsent(compId,
                k -> new C4Component(compId, entity.entityClass(), "Entity", 
                    "Table: " + entity.entityClass().toLowerCase(), "db"));
            components.add(comp);
        }

        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            C4Component ctrlComp = controllerComponents.get("ctrl_" + sanitizeId(endpoint.controllerClass()));
            if (ctrlComp != null) {
                for (VaadinView view : vaadinModel.views()) {
                    if (view.routePath().equals(endpoint.path()) || 
                        endpoint.path().contains(view.routePath().replace("{id}", ""))) {
                        C4Component viewComp = viewComponents.get(view.viewClass());
                        if (viewComp != null) {
                            relationships.add(new C4Relationship(
                                viewComp.id(), ctrlComp.id(),
                                "Navigates to " + endpoint.httpMethod() + " " + endpoint.path(),
                                "HTTPS/JSON"
                            ));
                        }
                    }
                }
            }
        }

        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            C4Component ctrlComp = controllerComponents.get("ctrl_" + sanitizeId(endpoint.controllerClass()));
            if (ctrlComp == null) continue;
            
            String ctrlName = endpoint.controllerClass().replace("Controller", "");
            for (Map.Entry<String, C4Component> entry : serviceComponents.entrySet()) {
                String svcName = entry.getValue().name().replace("Service", "");
                if (ctrlName.equalsIgnoreCase(svcName) || 
                    ctrlName.contains(svcName) || svcName.contains(ctrlName)) {
                    relationships.add(new C4Relationship(
                        ctrlComp.id(), entry.getValue().id(),
                        "Calls service",
                        "In-process"
                    ));
                    break;
                }
            }
        }

        for (EntityField entity : backendModel.entityFields()) {
            C4Component entComp = entityComponents.get("ent_" + sanitizeId(entity.entityClass()));
            if (entComp == null) continue;
            
            for (Map.Entry<String, C4Component> entry : serviceComponents.entrySet()) {
                String svcName = entry.getValue().name().toLowerCase();
                String entName = entity.entityClass().toLowerCase();
                if (svcName.contains(entName) || entName.contains(svcName.replace("service", ""))) {
                    relationships.add(new C4Relationship(
                        entry.getValue().id(), entComp.id(),
                        "Reads/Writes",
                        "JDBC/JPA"
                    ));
                    break;
                }
            }
        }

        for (VaadinView view : vaadinModel.views()) {
            C4Component viewComp = viewComponents.get(view.viewClass());
            if (viewComp == null) continue;
            
            for (ControllerEndpoint endpoint : backendModel.endpoints()) {
                C4Component ctrlComp = controllerComponents.get("ctrl_" + sanitizeId(endpoint.controllerClass()));
                if (ctrlComp != null && 
                    (view.routePath().equals(endpoint.path()) ||
                     endpoint.path().contains(view.routePath().replace("{id}", "")))) {
                    relationships.add(new C4Relationship(
                        viewComp.id(), ctrlComp.id(),
                        "Navigates to " + endpoint.httpMethod() + " " + endpoint.path(),
                        "HTTPS/JSON"
                    ));
                }
            }
        }

        List<C4Container> containers = List.of(
            new C4Container("web", "Web Application", "Vaadin Frontend", "User-facing web UI"),
            new C4Container("api", "REST API", "Spring Boot", "Backend REST endpoints"),
            new C4Container("service", "Service Layer", "Spring Services", "Business logic"),
            new C4Container("db", "Database", "PostgreSQL", "Persistent storage")
        );

        List<C4Component> uniqueComponents = components.stream()
            .collect(Collectors.toMap(C4Component::id, c -> c, (a, b) -> a))
            .values().stream().toList();

        List<C4Relationship> uniqueRelationships = relationships.stream()
            .collect(Collectors.toMap(r -> r.from() + "->" + r.to() + ":" + r.label(), r -> r, (a, b) -> a))
            .values().stream().toList();

        return new CapabilityMapReport(containers, uniqueComponents, uniqueRelationships);
    }

    private String sanitizeId(String name) {
        return name.replace(".", "_").replace("-", "_").replace("$", "_");
    }

    public String toC4Mermaid(CapabilityMapReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("C4Container\n");
        sb.append("title Capability Map\n\n");
        
        for (C4Container c : report.containers()) {
            sb.append(String.format("Container(%s, \"%s\", \"%s\", \"%s\")\n",
                c.id(), c.name(), c.technology(), c.description()));
        }
        sb.append("\n");
        
        for (C4Component c : report.components()) {
            sb.append(String.format("Component(%s, \"%s\", \"%s\", \"%s\", \"%s\")\n",
                c.id(), c.name(), c.type(), c.description(), c.containerId()));
        }
        sb.append("\n");
        
        for (C4Relationship r : report.relationships()) {
            sb.append(String.format("Rel(%s, %s, \"%s\", \"%s\")\n",
                r.from(), r.to(), r.label(), r.technology()));
        }
        
        return sb.toString();
    }

    public void generateDrawioDiagram(CapabilityMapReport report) {
        System.out.println("=== C4 Mermaid for drawio_mcp ===");
        System.out.println(toC4Mermaid(report));
    }
}