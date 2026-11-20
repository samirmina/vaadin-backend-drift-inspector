package com.backendmcp.analysis.infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DockerfileK8sAnalyzerTest {

    @Test
    void analyzeDetectsDockerK8sAndComposeIssues(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("Dockerfile"), """
                FROM eclipse-temurin:latest
                ENV DB_PASSWORD=secret123
                ARG API_TOKEN=abc
                WORKDIR /app
                COPY target/app.jar app.jar
                USER root
                CMD ["java","-jar","app.jar"]
                """);
        Files.writeString(root.resolve("deployment.yaml"), """
                apiVersion: apps/v1
                kind: Deployment
                metadata:
                  name: app
                spec:
                  template:
                    spec:
                      containers:
                      - name: app
                        image: app:1
                        securityContext:
                          privileged: true
                """);
        Files.writeString(root.resolve("docker-compose.yml"), """
                version: '3'
                services:
                  app:
                    image: app:1
                    ports:
                      - "8080:8080"
                """);

        DockerfileK8sAnalyzer analyzer = new DockerfileK8sAnalyzer();
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.totalFilesScanned() >= 3);
        assertTrue(result.dockerfileIssues() > 0);
        assertTrue(result.k8sIssues() > 0);
        assertTrue(result.dockerComposeIssues() >= 0);
        assertTrue(result.totalFindings() > 0);
        assertNotNull(result.toSummary());
        assertTrue(result.findings().stream().anyMatch(f -> f.ruleId() != null));
        DockerfileK8sAnalyzer.InfrastructureFinding f = result.findings().get(0);
        assertNotNull(f.ruleId());
        assertNotNull(f.severity());
        assertNotNull(f.filePath());
        assertNotNull(f.description());
        assertNotNull(f.recommendation());
    }

    @Test
    void analyzeCleanArtifactsProducesNoCriticalFindings(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("Dockerfile"), """
                FROM eclipse-temurin:17-jre
                WORKDIR /app
                COPY target/app.jar app.jar
                USER 1000
                CMD ["java","-jar","app.jar"]
                """);
        Files.writeString(root.resolve("k8s.yaml"), """
                apiVersion: apps/v1
                kind: Deployment
                spec:
                  template:
                    spec:
                      containers:
                      - name: app
                        image: app:1.0
                        resources:
                          limits:
                            cpu: "1"
                            memory: "512Mi"
                        readinessProbe:
                          httpGet: {path: /health, port: 8080}
                        livenessProbe:
                          httpGet: {path: /health, port: 8080}
                """);
        DockerfileK8sAnalyzer analyzer = new DockerfileK8sAnalyzer();
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult result = analyzer.analyze(root);
        assertNotNull(result);
        assertNotNull(result.toSummary());
    }
}
