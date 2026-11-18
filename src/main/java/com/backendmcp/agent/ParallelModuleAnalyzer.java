package com.backendmcp.agent;

import com.backendmcp.platform.TargetProject;
import com.backendmcp.incremental.AnalysisCache;
import com.backendmcp.spring.SpringBeanAnalyzer;
import com.backendmcp.spring.SpringConfigValidator;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.DriftReport;
import com.backendmcp.capability.CapabilityMapAnalyzer;
import com.backendmcp.capability.CapabilityMapReport;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.security.SecurityIntentAnalyzer;
import com.backendmcp.security.SecurityIntentReport;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * Agent Manager Worktree Integration for parallel module analysis.
 * <p>
 * Uses the Agent Manager to run analyzers in parallel across modules
 * by creating isolated worktrees for each module.
 */
public class ParallelModuleAnalyzer {

    private final Path projectRoot;
    private final ExecutorService executor;
    private final int maxParallelism;

    public ParallelModuleAnalyzer(Path projectRoot) {
        this(projectRoot, Runtime.getRuntime().availableProcessors());
    }

    public ParallelModuleAnalyzer(Path projectRoot, int maxParallelism) {
        this.projectRoot = projectRoot.toAbsolutePath().normalize();
        this.maxParallelism = Math.min(maxParallelism, 8); // Cap at 8
        this.executor = Executors.newFixedThreadPool(this.maxParallelism, 
            r -> {
                Thread t = new Thread(r);
                t.setDaemon(true);
                return t;
            });
    }

    /**
     * Analyze all modules in parallel using Spring Bean Analyzer.
     */
    public Map<TargetProject, SpringBeanAnalyzer.SpringBeanAnalysis> analyzeBeansParallel(TargetProject project) {
        List<TargetProject> modules = project.allProjects();
        return runParallel(modules, module -> {
            SpringBeanAnalyzer analyzer = new SpringBeanAnalyzer(module.root());
            return analyzer.analyzeSpringBeans(module.root(), true, false, AnalysisCache.createModuleCache(project.root(), module.name()));
        });
    }

    /**
     * Analyze all modules in parallel using Spring Config Validator.
     */
    public Map<TargetProject, SpringConfigValidator.ConfigValidationResult> analyzeConfigParallel(TargetProject project, String profile) {
        List<TargetProject> modules = project.allProjects();
        return runParallel(modules, module -> {
            SpringConfigValidator validator = new SpringConfigValidator(AnalysisCache.createModuleCache(project.root(), module.name()));
            return validator.validate(module.root(), profile, AnalysisCache.createModuleCache(project.root(), module.name()));
        });
    }

    /**
     * Analyze all modules in parallel using Vaadin Analyzer.
     */
    public Map<TargetProject, VaadinModel> analyzeVaadinParallel(TargetProject project) {
        List<TargetProject> modules = project.allProjects();
        return runParallel(modules, module -> {
            VaadinAnalyzer analyzer = new VaadinAnalyzer();
            return analyzer.analyze(module.root());
        });
    }

    /**
     * Analyze all modules in parallel using Security Intent Analyzer.
     */
    public Map<TargetProject, SecurityIntentReport> analyzeSecurityParallel(TargetProject project) {
        List<TargetProject> modules = project.allProjects();
        return runParallel(modules, module -> {
            SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(module.root());
            return analyzer.analyze(module.root());
        });
    }

    /**
     * Run drift analysis between specific backend and Vaadin module pairs in parallel.
     */
    public Map<ModulePair, DriftReport> analyzeDriftParallel(TargetProject project, List<ModulePair> pairs) {
        return runParallel(pairs, pair -> {
            TargetProject backendModule = project.subModule(pair.backendModule())
                .orElseThrow(() -> new IllegalArgumentException("Backend module not found: " + pair.backendModule()));
            TargetProject vaadinModule = project.subModule(pair.vaadinModule())
                .orElseThrow(() -> new IllegalArgumentException("Vaadin module not found: " + pair.vaadinModule()));
            
            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
            DriftDetector detector = new DriftDetector(config);
            return detector.detect(backendModule.root(), vaadinModule.root());
        });
    }

    /**
     * Run capability map analysis for all modules in parallel.
     */
    public Map<TargetProject, CapabilityMapReport> analyzeCapabilityMapParallel(TargetProject project) {
        List<TargetProject> modules = project.allProjects();
        return runParallel(modules, module -> {
            CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(module.root(), module.root());
            return analyzer.analyze(module.root(), module.root());
        });
    }

    /**
     * Generic parallel execution helper.
     */
    private <T, R> Map<T, R> runParallel(List<T> items, java.util.function.Function<T, R> analyzer) {
        Map<T, Future<R>> futures = new LinkedHashMap<>();
        
        for (T item : items) {
            Future<R> future = executor.submit(() -> analyzer.apply(item));
            futures.put(item, future);
        }
        
        Map<T, R> results = new LinkedHashMap<>();
        for (Map.Entry<T, Future<R>> entry : futures.entrySet()) {
            try {
                results.put(entry.getKey(), entry.getValue().get(5, TimeUnit.MINUTES));
            } catch (Exception e) {
                throw new RuntimeException("Parallel analysis failed for " + entry.getKey(), e);
            }
        }
        return results;
    }

    /**
     * Shutdown the executor.
     */
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(60, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Pair of modules for cross-module analysis.
     */
    public record ModulePair(String backendModule, String vaadinModule) {}

    /**
     * Create a ParallelModuleAnalyzer from a project root.
     */
    public static ParallelModuleAnalyzer create(Path projectRoot) {
        Optional<TargetProject> project = TargetProject.discover(projectRoot);
        if (project.isEmpty()) {
            throw new IllegalArgumentException("No recognized project at: " + projectRoot);
        }
        return new ParallelModuleAnalyzer(projectRoot);
    }
}