package com.backendmcp.crossmodule;

import com.backendmcp.dependency.DependencyAnalyzer;
import com.backendmcp.dependency.DependencyEdge;
import com.backendmcp.dependency.DependencyModel;
import com.backendmcp.dependency.DependencyNode;
import com.backendmcp.platform.TargetProject;

import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Analyzes cross-module dependencies in a multi-module Maven/Gradle project.
 * Detects inter-module class dependencies, module coupling, and circular dependencies between modules.
 */
public class CrossModuleDependencyAnalyzer {

    private final DependencyAnalyzer dependencyAnalyzer;

    public CrossModuleDependencyAnalyzer(Path projectRoot) {
        this.dependencyAnalyzer = new DependencyAnalyzer(projectRoot);
    }

    public CrossModuleDependencyReport analyze(TargetProject project) {
        List<TargetProject> allProjects = project.allProjects();
        
        // Analyze each module independently
        Map<String, ModuleAnalysis> moduleAnalyses = new HashMap<>();
        for (TargetProject module : allProjects) {
            ModuleAnalysis analysis = analyzeModule(module);
            moduleAnalyses.put(module.name(), analysis);
        }
        
        // Build inter-module dependency graph
        InterModuleGraph interModuleGraph = buildInterModuleGraph(allProjects, moduleAnalyses);
        
        // Detect module-level circular dependencies
        Map<String, List<String>> moduleCycles = detectModuleCycles(interModuleGraph);
        
        // Calculate module metrics
        ModuleMetrics metrics = calculateModuleMetrics(moduleAnalyses, interModuleGraph);
        
        return new CrossModuleDependencyReport(
            moduleAnalyses,
            interModuleGraph,
            moduleCycles,
            metrics
        );
    }
    
    private ModuleAnalysis analyzeModule(TargetProject module) {
        DependencyModel model = dependencyAnalyzer.analyze(module.root());
        
        // Group nodes by package
        Map<String, List<DependencyNode>> nodesByPackage = model.nodes().stream()
            .collect(Collectors.groupingBy(DependencyNode::packageName));
        
        // Internal edges (within module)
        List<DependencyEdge> internalEdges = model.edges().stream()
            .filter(e -> isInternalEdge(e, module))
            .toList();
        
        // External edges (from this module to others)
        List<DependencyEdge> externalOutgoingEdges = model.edges().stream()
            .filter(e -> isOutgoingExternalEdge(e, module))
            .toList();
        
        // External edges (from other modules to this module) - will be filled later
        
        return new ModuleAnalysis(
            module.name(),
            module.root().toString(),
            model.nodes(),
            internalEdges,
            externalOutgoingEdges,
            new ArrayList<>(), // incoming external edges filled later
            nodesByPackage,
            model.cycles()
        );
    }
    
    private boolean isInternalEdge(DependencyEdge edge, TargetProject module) {
        return isNodeInModule(edge.sourceClass(), module) && isNodeInModule(edge.targetClass(), module);
    }
    
    private boolean isOutgoingExternalEdge(DependencyEdge edge, TargetProject module) {
        return isNodeInModule(edge.sourceClass(), module) && !isNodeInModule(edge.targetClass(), module);
    }
    
    private boolean isNodeInModule(String className, TargetProject module) {
        String moduleRoot = module.root().toString();
        Path classPath = module.root().resolve(className.replace(".", "/") + ".java");
        return classPath.startsWith(module.root()) || className.startsWith(module.name().toLowerCase().replace("-", "."));
    }
    
    private InterModuleGraph buildInterModuleGraph(List<TargetProject> allProjects, Map<String, ModuleAnalysis> moduleAnalyses) {
        Map<String, List<String>> moduleDependencies = new HashMap<>();
        Map<String, List<String>> moduleDependents = new HashMap<>();
        
        // For each module, find which other modules it depends on
        for (TargetProject module : allProjects) {
            ModuleAnalysis analysis = moduleAnalyses.get(module.name());
            if (analysis == null) continue;
            
            Set<String> dependsOn = new HashSet<>();
            for (DependencyEdge edge : analysis.externalOutgoingEdges()) {
                String targetModule = findModuleForClass(edge.targetClass(), allProjects);
                if (targetModule != null && !targetModule.equals(module.name())) {
                    dependsOn.add(targetModule);
                }
            }
            moduleDependencies.put(module.name(), new ArrayList<>(dependsOn));
        }
        
        // Build reverse mapping (dependents)
        for (Map.Entry<String, List<String>> entry : moduleDependencies.entrySet()) {
            String source = entry.getKey();
            for (String target : entry.getValue()) {
                moduleDependents.computeIfAbsent(target, k -> new ArrayList<>()).add(source);
            }
        }
        
        return new InterModuleGraph(moduleDependencies, moduleDependents);
    }
    
    private String findModuleForClass(String className, List<TargetProject> allProjects) {
        for (TargetProject module : allProjects) {
            if (isNodeInModule(className, module)) {
                return module.name();
            }
        }
        return null;
    }
    
    private Map<String, List<String>> detectModuleCycles(InterModuleGraph graph) {
        Map<String, List<String>> adjacency = new HashMap<>(graph.moduleDependencies());
        Map<String, List<String>> cycles = new HashMap<>();
        Set<String> visited = new HashSet<>();
        Set<String> inStack = new HashSet<>();
        List<String> path = new ArrayList<>();
        
        for (String node : adjacency.keySet()) {
            if (!visited.contains(node)) {
                dfsModuleCycles(node, adjacency, visited, inStack, path, cycles);
            }
        }
        
        return cycles;
    }
    
    private void dfsModuleCycles(String node, Map<String, List<String>> adjacency,
                                  Set<String> visited, Set<String> inStack,
                                  List<String> path, Map<String, List<String>> cycles) {
        visited.add(node);
        inStack.add(node);
        path.add(node);
        
        List<String> neighbors = adjacency.getOrDefault(node, List.of());
        for (String neighbor : neighbors) {
            if (!visited.contains(neighbor)) {
                dfsModuleCycles(neighbor, adjacency, visited, inStack, path, cycles);
            } else if (inStack.contains(neighbor)) {
                int cycleStart = path.indexOf(neighbor);
                List<String> cycle = new ArrayList<>(path.subList(cycleStart, path.size()));
                cycle.add(neighbor); // Close the cycle
                cycles.put(node, cycle);
            }
        }
        
        path.remove(path.size() - 1);
        inStack.remove(node);
    }
    
    private ModuleMetrics calculateModuleMetrics(Map<String, ModuleAnalysis> moduleAnalyses, InterModuleGraph graph) {
        Map<String, Integer> afferentCoupling = new HashMap<>(); // Ca - incoming
        Map<String, Integer> efferentCoupling = new HashMap<>(); // Ce - outgoing
        Map<String, Double> instability = new HashMap<>(); // I = Ce / (Ca + Ce)
        
        for (String module : moduleAnalyses.keySet()) {
            int ca = graph.moduleDependents().getOrDefault(module, List.of()).size();
            int ce = graph.moduleDependencies().getOrDefault(module, List.of()).size();
            
            afferentCoupling.put(module, ca);
            efferentCoupling.put(module, ce);
            
            double i = (ca + ce) == 0 ? 0.0 : (double) ce / (ca + ce);
            instability.put(module, i);
        }
        
        return new ModuleMetrics(afferentCoupling, efferentCoupling, instability);
    }
    
    // Records for the report
    public record CrossModuleDependencyReport(
        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion") String schemaVersion,
        Map<String, ModuleAnalysis> moduleAnalyses,
        InterModuleGraph interModuleGraph,
        Map<String, List<String>> moduleCycles,
        ModuleMetrics metrics
    ) {
        public CrossModuleDependencyReport(Map<String, ModuleAnalysis> moduleAnalyses,
                                           InterModuleGraph interModuleGraph,
                                           Map<String, List<String>> moduleCycles,
                                           ModuleMetrics metrics) {
            this("2.0", moduleAnalyses, interModuleGraph, moduleCycles, metrics);
        }
        public String toSummary() {
            return "CrossModuleDependencyReport[schemaVersion=" + schemaVersion
                    + ", modules=" + (moduleAnalyses == null ? 0 : moduleAnalyses.size())
                    + ", cycles=" + (moduleCycles == null ? 0 : moduleCycles.size()) + "]";
        }
    }
    
    public record ModuleAnalysis(
        String moduleName,
        String modulePath,
        List<DependencyNode> allNodes,
        List<DependencyEdge> internalEdges,
        List<DependencyEdge> externalOutgoingEdges,
        List<DependencyEdge> externalIncomingEdges,
        Map<String, List<DependencyNode>> nodesByPackage,
        Map<String, List<String>> internalCycles
    ) {}
    
    public record InterModuleGraph(
        Map<String, List<String>> moduleDependencies,   // module -> modules it depends on
        Map<String, List<String>> moduleDependents      // module -> modules that depend on it
    ) {}
    
    public record ModuleMetrics(
        Map<String, Integer> afferentCoupling,   // Ca - incoming dependencies
        Map<String, Integer> efferentCoupling,   // Ce - outgoing dependencies
        Map<String, Double> instability          // I = Ce / (Ca + Ce)
    ) {}
}