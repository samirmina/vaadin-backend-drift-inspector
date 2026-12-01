package com.backendmcp.analysis;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.visitor.VoidVisitorAdapter;

import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class AstAnalyzer {

    private final JavaParser parser;

    public AstAnalyzer() {
        this.parser = new JavaParser();
    }

    public Map<String, List<String>> analyze(Path file) {
        return analyze(file, null);
    }

    public Map<String, List<String>> analyze(Path file, com.backendmcp.config.DriftInspectorConfig config) {
        Map<String, List<String>> result = new HashMap<>();
        try {
            CompilationUnit cu = new JavaParser().parse(file).getResult().orElseThrow();
            
            List<String> classes = new ArrayList<>();
            List<String> methods = new ArrayList<>();
            List<String> fields = new ArrayList<>();
            
            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                classes.add(clazz.getNameAsString());
                
                clazz.getMethods().forEach(method -> {
                    methods.add(method.getNameAsString());
                });
                
                clazz.getFields().forEach(field -> {
                    field.getVariables().forEach(v -> fields.add(v.getNameAsString()));
                });
            });
            
            result.put("classes", classes);
            result.put("methods", methods);
            result.put("fields", fields);
            
        } catch (Exception e) {
            result.put("error", List.of(e.getMessage()));
        }
        return result;
    }
}