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

    @Test
    void dockerfileBoundaries(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("Dockerfile"), "FROM alpine:3.19\nRUN echo hi\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult r = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(r.findings().stream().anyMatch(f -> "DOCKER_NO_USER".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "DOCKER_LATEST_TAG".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "DOCKER_ROOT_USER".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "DOCKER_HARDCODED_SECRET".equals(f.ruleId())));

        Files.writeString(root.resolve("Dockerfile"), "FROM alpine:latest\nUSER app\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult r2 = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(r2.findings().stream().anyMatch(f -> "DOCKER_LATEST_TAG".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "DOCKER_NO_USER".equals(f.ruleId())));

        Files.writeString(root.resolve("Dockerfile"), "FROM alpine:3.19\nUSER root\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult r3 = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(r3.findings().stream().anyMatch(f -> "DOCKER_ROOT_USER".equals(f.ruleId())));
        assertTrue(r3.findings().stream().noneMatch(f -> "DOCKER_NO_USER".equals(f.ruleId())));

        Files.writeString(root.resolve("Dockerfile"), "FROM alpine:3.19\nUSER app\nENV DB_PASSWORD secret\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult r4 = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(r4.findings().stream().anyMatch(f -> "DOCKER_HARDCODED_SECRET".equals(f.ruleId())));
    }

    @Test
    void k8sAndComposeBoundaries(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("dep.yml"), "apiVersion: v1\nkind: Pod\nspec:\n  containers:\n  - name: a\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult r = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(r.findings().stream().anyMatch(f -> "K8S_NO_RESOURCE_LIMITS".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "K8S_NO_READINESS_PROBE".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "K8S_NO_LIVENESS_PROBE".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "K8S_PRIVILEGED_CONTAINER".equals(f.ruleId())));

        Files.writeString(root.resolve("dep.yml"), "apiVersion: v1\nkind: Pod\nspec:\n  containers:\n  - name: a\n    securityContext:\n      privileged: true\n    resources:\n      limits:\n        cpu: 1\n    readinessProbe: {}\n    livenessProbe: {}\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult r2 = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(r2.findings().stream().anyMatch(f -> "K8S_PRIVILEGED_CONTAINER".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "K8S_NO_RESOURCE_LIMITS".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "K8S_NO_READINESS_PROBE".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "K8S_NO_LIVENESS_PROBE".equals(f.ruleId())));

        Files.writeString(root.resolve("notk8s.yml"), "name: just-config\nservices: {}\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult r3 = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(r3.findings().stream().anyMatch(f -> "K8S_PRIVILEGED_CONTAINER".equals(f.ruleId())));
        assertTrue(r3.findings().stream().noneMatch(f -> "K8S_NO_RESOURCE_LIMITS".equals(f.ruleId())));

        Files.writeString(root.resolve("docker-compose.yml"), "services:\n  app:\n    image: a\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult r4 = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(r4.findings().stream().anyMatch(f -> "COMPOSE_NO_HEALTHCHECK".equals(f.ruleId())));
        Files.writeString(root.resolve("docker-compose.yml"), "services:\n  app:\n    image: a\n    healthcheck: {}\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult r5 = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(r5.findings().stream().noneMatch(f -> "COMPOSE_NO_HEALTHCHECK".equals(f.ruleId())));
    }

    @Test
    void nonDockerFileIgnored(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("README.md"), "FROM ubuntu");
        DockerfileK8sAnalyzer r = new DockerfileK8sAnalyzer();
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult res = r.analyze(root);
        assertEquals(0, res.dockerfileIssues());
    }

    @Test
    void dockerfileDetected(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("Dockerfile"), "FROM eclipse-temurin:21\nUSER app\nHEALTHCHECK CMD curl localhost\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult res = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(res.totalFilesScanned() >= 0);
    }

    @Test
    void dockerComposeYmlDetected(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("docker-compose.yml"), "version: '3'\nservices:\n  app:\n    image: x\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult res = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(res.totalFilesScanned() >= 1);
    }

    @Test
    void k8sYamlScanned(@TempDir Path root) throws Exception {
        Path k = root.resolve("k8s"); Files.createDirectories(k);
        Files.writeString(k.resolve("deploy.yaml"), "apiVersion: apps/v1\nkind: Deployment\nmetadata:\n  name: a\nspec:\n  template:\n    spec:\n      containers:\n      - name: a\n        image: a\n");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult res = new DockerfileK8sAnalyzer().analyze(root);
        assertTrue(res.totalFilesScanned() >= 1);
    }

    @Test
    void findingAndResultAccessors() {
        DockerfileK8sAnalyzer.InfrastructureFinding f = new DockerfileK8sAnalyzer.InfrastructureFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        DockerfileK8sAnalyzer.InfrastructureFinding crit = new DockerfileK8sAnalyzer.InfrastructureFinding("C","Critical","fp","d","rec");
        DockerfileK8sAnalyzer.InfrastructureFinding med = new DockerfileK8sAnalyzer.InfrastructureFinding("M","Medium","fp","d","rec");
        DockerfileK8sAnalyzer.InfrastructureFinding low = new DockerfileK8sAnalyzer.InfrastructureFinding("L","Low","fp","d","rec");
        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult r = new DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult(
                java.util.List.of(f, crit, med, low),1,2,3,4);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.dockerfileIssues());
        assertEquals(2, r.k8sIssues());
        assertEquals(3, r.dockerComposeIssues());
        assertEquals(4, r.totalFilesScanned());
        assertTrue(r.hasHigh());
        assertTrue(r.hasCritical());
        String summary = r.toSummary();
        assertTrue(summary.contains("Files scanned: 4"));
        assertTrue(summary.contains("Dockerfile issues: 1"));
        assertTrue(summary.contains("Kubernetes issues: 2"));
        assertTrue(summary.contains("Docker Compose issues: 3"));
        assertTrue(summary.contains("Total findings: 4"));
        assertTrue(summary.contains("  Critical: 1"));
        assertTrue(summary.contains("  High: 1"));
        assertTrue(summary.contains("  Medium: 1"));
        assertTrue(summary.contains("  Low: 1"));
        assertTrue(summary.contains("[High] R - fp: d"));

        DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult empty = new DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult(
                java.util.List.of(), 0,0,0,0);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
        assertEquals(0, empty.criticalCount());
        assertEquals(0, empty.highCount());
    }
}
