package com.backendmcp.pipeline;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class PipelineAnalyzer {

    private final JavaParser parser;

    public PipelineAnalyzer(Path backendRoot) {
        this.parser = new JavaParser();
    }

    public PipelineAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public PipelineAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {
        List<PipelineStage> allStages = new ArrayList<>();
        List<DataDependency> allDependencies = new ArrayList<>();

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<PipelineStage> stages = analyzeFile(file);
                        allStages.addAll(stages);
                    } catch (Exception e) {
                        // Skip parse errors
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory", e);
        }

        Map<String, List<String>> pipelineChains = buildPipelineChains(allStages);
        Map<String, List<String>> dataFlowChains = buildDataFlowChains(allDependencies);

        int sequentialStages = (int) allStages.stream()
            .filter(s -> !s.parallelizable())
            .count();
        int parallelizableStages = (int) allStages.stream()
            .filter(PipelineStage::parallelizable)
            .count();
        int criticalPathLength = calculateCriticalPathLength(allStages);

        PipelineAnalysisResult result = new PipelineAnalysisResult(
            allStages,
            allDependencies,
            allStages.size(),
            allDependencies.size(),
            sequentialStages,
            parallelizableStages,
            criticalPathLength,
            pipelineChains,
            dataFlowChains
        );
        return result;
    }

    private List<PipelineStage> analyzeFile(Path file) {
        List<PipelineStage> stages = new ArrayList<>();

        try {
            CompilationUnit cu = parser.parse(file).getResult().orElseThrow();
            String packageName = cu.getPackageDeclaration()
                .map(p -> p.getNameAsString())
                .orElse("");

            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                String className = packageName.isEmpty() ?
                    clazz.getNameAsString() : packageName + "." + clazz.getNameAsString();

                clazz.getMethods().forEach(method ->
                    method.getBody().ifPresent(body ->
                        analyzeBlock(body, className, method.getNameAsString(), stages)));
            });
        } catch (Exception e) {
            // Skip parse errors
        }

        return stages;
    }

    private void analyzeBlock(BlockStmt block,
                              String className,
                              String methodName,
                              List<PipelineStage> stages) {
        block.getStatements().forEach(stmt ->
            analyzeStatement(stmt, className, methodName, stages));
    }

    private void analyzeStatement(Statement stmt,
                                   String className,
                                   String methodName,
                                   List<PipelineStage> stages) {

        stmt.findAll(MethodCallExpr.class).forEach(call ->
            analyzeMethodCall(call, className, methodName, stages));

        stmt.findAll(AssignExpr.class).forEach(assign ->
            analyzeAssignment(assign, className, methodName, stages));

        stmt.findAll(ObjectCreationExpr.class).forEach(creation ->
            analyzeObjectCreation(creation, className, methodName, stages));

        stmt.findAll(BlockStmt.class).forEach(block ->
            analyzeBlock(block, className, methodName, stages));
    }

    private void analyzeMethodCall(MethodCallExpr call,
                                   String className,
                                   String methodName,
                                   List<PipelineStage> stages) {
        String calledMethod = call.getNameAsString();
        String scope = call.getScope()
            .map(s -> s.toString())
            .orElse("this");

        String outputType = "unknown";
        String inputType = call.getArguments().isEmpty() ? "none" :
            call.getArguments().get(0).toString();

        boolean isDataTransform = isDataTransformMethod(calledMethod);
        boolean isParallelizable = isParallelizableMethod(calledMethod);

        String description = "Call " + calledMethod + "()" +
            (scope.equals("this") ? "" : " on " + scope);

        stages.add(new PipelineStage(
            stageId(className, methodName),
            calledMethod,
            className,
            methodName,
            inputType,
            outputType,
            description,
            List.of(),
            isParallelizable,
            calculateComplexity(calledMethod)
        ));
    }

    private PipelineStage analyzeAssignment(AssignExpr assign,
                                            String className,
                                            String methodName,
                                            List<PipelineStage> stages) {
        Expression target = assign.getTarget();
        Expression value = assign.getValue();

        String targetName = target.toString();
        String valueType = value.toString();

        String description = "Assign " + targetName + " = " + valueType.substring(0, Math.min(valueType.length(), 30));

        stages.add(new PipelineStage(
            stageId(className, "assign_" + targetName),
            "assign_" + targetName,
            className,
            methodName,
            valueType,
            targetName,
            description,
            List.of(),
            true,
            1
        ));
        return stages.get(stages.size() - 1);
    }

    private PipelineStage analyzeReturn(ReturnStmt ret,
                                        String className,
                                        String methodName,
                                        List<PipelineStage> stages) {
        Expression expr = ret.getExpression().orElse(null);
        String exprType = expr != null ? expr.toString() : "void";

        stages.add(new PipelineStage(
            stageId(className, "return"),
            "return",
            className,
            methodName,
            exprType,
            "void",
            "Return " + exprType,
            List.of(),
            true,
            1
        ));
        return stages.get(stages.size() - 1);
    }

    private PipelineStage analyzeIf(IfStmt ifStmt,
                                    String className,
                                    String methodName,
                                    List<PipelineStage> stages) {
        stages.add(new PipelineStage(
            stageId(className, "if"),
            "if",
            className,
            methodName,
            "boolean",
            "void",
            "Conditional branch",
            List.of(),
            true,
            2
        ));
        return stages.get(stages.size() - 1);
    }

    private PipelineStage analyzeFor(ForStmt forStmt,
                                     String className,
                                     String methodName,
                                     List<PipelineStage> stages) {
        stages.add(new PipelineStage(
            stageId(className, "for"),
            "for",
            className,
            methodName,
            "collection",
            "void",
            "Iteration loop",
            List.of(),
            false,
            3
        ));
        return stages.get(stages.size() - 1);
    }

    private PipelineStage analyzeForEach(ForEachStmt forEachStmt,
                                         String className,
                                         String methodName,
                                         List<PipelineStage> stages) {
        stages.add(new PipelineStage(
            stageId(className, "forEach"),
            "forEach",
            className,
            methodName,
            "collection",
            "void",
            "For-each iteration",
            List.of(),
            false,
            3
        ));
        return stages.get(stages.size() - 1);
    }

    private boolean isDataTransformMethod(String methodName) {
        Set<String> transformMethods = Set.of(
            "map", "filter", "flatMap", "reduce", "collect",
            "mapToObj", "mapToInt", "mapToLong", "mapToDouble",
            "peek", "sorted", "distinct", "limit", "skip"
        );
        return transformMethods.contains(methodName);
    }

    private boolean isParallelizableMethod(String methodName) {
        Set<String> parallelizable = Set.of(
            "map", "filter", "distinct", "peek", "mapToObj",
            "mapToInt", "mapToLong", "mapToDouble"
        );
        return parallelizable.contains(methodName);
    }

    private int calculateComplexity(String methodName) {
        switch (methodName) {
            case "map":
            case "filter":
            case "peek":
            case "distinct":
                return 1;
            case "flatMap":
            case "reduce":
            case "collect":
                return 3;
            default:
                return 2;
        }
    }

    private String stageId(String className, String methodName) {
        return className.replace('.', '.') + "#" + methodName;
    }

    private String inputType(MethodCallExpr call) {
        if (call.getArguments().isEmpty()) return "none";
        return call.getArguments().get(0).toString();
    }

    private void analyzeObjectCreation(ObjectCreationExpr creation,
                                       String className,
                                       String methodName,
                                       List<PipelineStage> stages) {
        String typeName = creation.getType().toString();

        if (typeName.contains("Button") || typeName.contains("TextField") ||
            typeName.contains("ComboBox") || typeName.contains("Grid") ||
            typeName.contains("DatePicker") || typeName.contains("CheckBox")) {

            stages.add(new PipelineStage(
                stageId(className, "new_" + typeName),
                "new_" + typeName,
                className,
                methodName,
                typeName,
                typeName,
                "Create " + typeName + " instance",
                List.of(),
                true,
                1
            ));
        }
    }

    private Map<String, List<String>> buildPipelineChains(List<PipelineStage> stages) {
        Map<String, List<String>> chains = new HashMap<>();

        for (int i = 0; i < stages.size(); i++) {
            PipelineStage stage = stages.get(i);
            List<String> dependents = new ArrayList<>();

            for (int j = i + 1; j < stages.size(); j++) {
                PipelineStage next = stages.get(j);
                if (isDependentOn(stage, next)) {
                    dependents.add(next.stageId());
                }
            }

            chains.put(stage.stageId(), dependents);
        }

        return chains;
    }

    private boolean isDependentOn(PipelineStage stageA, PipelineStage stageB) {
        return stageB.inputType().equals(stageA.outputType()) &&
               !stageA.stageId().equals(stageB.stageId());
    }

    private Map<String, List<String>> buildDataFlowChains(List<DataDependency> dependencies) {
        Map<String, List<String>> chains = new HashMap<>();

        dependencies.forEach(dep ->
            chains.computeIfAbsent(dep.sourceVariable(), k -> new ArrayList<>())
                .add(dep.targetVariable()));

        return chains;
    }

    private int calculateCriticalPathLength(List<PipelineStage> stages) {
        Map<String, Integer> depthMap = new HashMap<>();

        List<PipelineStage> sorted = new ArrayList<>(stages);

        for (PipelineStage stage : sorted) {
            int maxDepth = 0;
            for (PipelineStage other : sorted) {
                if (isDependentOn(stage, other)) {
                    int otherDepth = depthMap.getOrDefault(other.stageId(), 0);
                    depthMap.put(other.stageId(), Math.max(otherDepth, maxDepth + 1));
                }
            }
        }

        return depthMap.values().stream()
            .max(Integer::compare)
            .orElse(0) + 1;
    }
}
