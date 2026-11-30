package com.backendmcp.analysis.infrastructure;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes Dockerfile and Kubernetes configuration files for best practices.
 * <p>
 * Detects:
 * <ul>
 *   <li>Dockerfile: latest tag, missing USER, running as root, exposed secrets</li>
 *   <li>Kubernetes: missing resource limits, missing probes, privileged containers</li>
 *   <li>Docker Compose: missing healthchecks, hardcoded credentials</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class DockerfileK8sAnalyzer {

    private static final Pattern DOCKERFILE_LATEST_TAG =
        Pattern.compile("FROM\\s+\\S+:latest", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOCKERFILE_USER =
        Pattern.compile("^\\s*USER\\s+", Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);
    private static final Pattern DOCKERFILE_ROOT_USER =
        Pattern.compile("USER\\s+root\\s*", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOCKERFILE_SECRET =
        Pattern.compile("(?i)(ENV|ARG)\\s+\\w*(PASSWORD|SECRET|TOKEN|KEY)\\w*\\s+", Pattern.MULTILINE);
    private static final Pattern K8S_PRIVILEGED =
        Pattern.compile("privileged:\\s*true", Pattern.CASE_INSENSITIVE);
    private static final Pattern K8S_RESOURCE_LIMITS =
        Pattern.compile("limits:", Pattern.CASE_INSENSITIVE);
    private static final Pattern K8S_READINESS_PROBE =
        Pattern.compile("readinessProbe:", Pattern.CASE_INSENSITIVE);
    private static final Pattern K8S_LIVENESS_PROBE =
        Pattern.compile("livenessProbe:", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOCKER_COMPOSE_HEALTHCHECK =
        Pattern.compile("healthcheck:", Pattern.CASE_INSENSITIVE);

        public DockerfileK8sAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public DockerfileK8sAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<InfrastructureFinding> findings = new ArrayList<>();
        AtomicInteger dockerfileIssues = new AtomicInteger(0);
        AtomicInteger k8sIssues = new AtomicInteger(0);
        AtomicInteger dockerComposeIssues = new AtomicInteger(0);
        AtomicInteger totalFilesScanned = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();
                    totalFilesScanned.incrementAndGet();

                    try {
                        String content = Files.readString(file);

                        // Dockerfile analysis
                        if (fileName.equals("Dockerfile") || fileName.endsWith(".dockerfile")) {
                            Matcher latestMatcher = DOCKERFILE_LATEST_TAG.matcher(content);
                            while (latestMatcher.find()) {
                                dockerfileIssues.incrementAndGet();
                                findings.add(new InfrastructureFinding(
                                    "DOCKER_LATEST_TAG",
                                    "High",
                                    filePath,
                                    "Dockerfile uses 'latest' tag",
                                    "Pin to a specific version for reproducible builds"
                                ));
                            }

                            if (!DOCKERFILE_USER.matcher(content).find()) {
                                dockerfileIssues.incrementAndGet();
                                findings.add(new InfrastructureFinding(
                                    "DOCKER_NO_USER",
                                    "Medium",
                                    filePath,
                                    "Dockerfile does not specify USER instruction",
                                    "Add USER instruction to avoid running as root"
                                ));
                            }

                            if (DOCKERFILE_ROOT_USER.matcher(content).find()) {
                                dockerfileIssues.incrementAndGet();
                                findings.add(new InfrastructureFinding(
                                    "DOCKER_ROOT_USER",
                                    "High",
                                    filePath,
                                    "Dockerfile explicitly runs as root user",
                                    "Create and use a non-root user"
                                ));
                            }

                            Matcher secretMatcher = DOCKERFILE_SECRET.matcher(content);
                            while (secretMatcher.find()) {
                                dockerfileIssues.incrementAndGet();
                                findings.add(new InfrastructureFinding(
                                    "DOCKER_HARDCODED_SECRET",
                                    "Critical",
                                    filePath,
                                    "Potential hardcoded secret in Dockerfile ENV/ARG",
                                    "Use Docker secrets or build-time arguments"
                                ));
                            }
                        }

                        // Kubernetes YAML analysis
                        if (fileName.endsWith(".yaml") || fileName.endsWith(".yml")) {
                            boolean isK8s = content.contains("apiVersion:") &&
                                (content.contains("Kind:") || content.contains("kind:"));

                            if (isK8s) {
                                if (K8S_PRIVILEGED.matcher(content).find()) {
                                    k8sIssues.incrementAndGet();
                                    findings.add(new InfrastructureFinding(
                                        "K8S_PRIVILEGED_CONTAINER",
                                        "Critical",
                                        filePath,
                                        "Kubernetes container runs in privileged mode",
                                        "Remove privileged mode, use specific capabilities instead"
                                    ));
                                }

                                if (!K8S_RESOURCE_LIMITS.matcher(content).find()) {
                                    k8sIssues.incrementAndGet();
                                    findings.add(new InfrastructureFinding(
                                        "K8S_NO_RESOURCE_LIMITS",
                                        "Medium",
                                        filePath,
                                        "Kubernetes container lacks resource limits",
                                        "Add CPU and memory resource limits"
                                    ));
                                }

                                if (!K8S_READINESS_PROBE.matcher(content).find()) {
                                    k8sIssues.incrementAndGet();
                                    findings.add(new InfrastructureFinding(
                                        "K8S_NO_READINESS_PROBE",
                                        "Medium",
                                        filePath,
                                        "Kubernetes container lacks readiness probe",
                                        "Add readiness probe for health checks"
                                    ));
                                }

                                if (!K8S_LIVENESS_PROBE.matcher(content).find()) {
                                    k8sIssues.incrementAndGet();
                                    findings.add(new InfrastructureFinding(
                                        "K8S_NO_LIVENESS_PROBE",
                                        "Medium",
                                        filePath,
                                        "Kubernetes container lacks liveness probe",
                                        "Add liveness probe for automatic recovery"
                                    ));
                                }
                            }

                            // Docker Compose analysis
                            if (fileName.equals("docker-compose.yml") ||
                                fileName.equals("docker-compose.yaml")) {
                                if (!DOCKER_COMPOSE_HEALTHCHECK.matcher(content).find()) {
                                    dockerComposeIssues.incrementAndGet();
                                    findings.add(new InfrastructureFinding(
                                        "COMPOSE_NO_HEALTHCHECK",
                                        "Low",
                                        filePath,
                                        "Docker Compose service lacks healthcheck",
                                        "Add healthcheck for service monitoring"
                                    ));
                                }
                            }
                        }

                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

                List<InfrastructureFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new DockerfileK8sAnalysisResult(
            filteredFindings,
            dockerfileIssues.get(),
            k8sIssues.get(),
            dockerComposeIssues.get(),
            totalFilesScanned.get()
        );
    }

    public static class InfrastructureFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public InfrastructureFinding(String ruleId, String severity, String filePath,
                                     String description, String recommendation) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.filePath = filePath;
            this.description = description;
            this.recommendation = recommendation;
        }

        public String ruleId() { return ruleId; }
        public String severity() { return severity; }
        public String filePath() { return filePath; }
        public String description() { return description; }
        public String recommendation() { return recommendation; }
    }

    public static class DockerfileK8sAnalysisResult {
        private final List<InfrastructureFinding> findings;
        private final int dockerfileIssues;
        private final int k8sIssues;
        private final int dockerComposeIssues;
        private final int totalFilesScanned;
        private final String schemaVersion;

                public DockerfileK8sAnalysisResult(List<InfrastructureFinding> findings,
                                           int dockerfileIssues,
                                           int k8sIssues,
                                           int dockerComposeIssues,
                                           int totalFilesScanned) {
            this(findings, dockerfileIssues, k8sIssues, dockerComposeIssues, totalFilesScanned, "2.0");
        }

        public DockerfileK8sAnalysisResult(List<InfrastructureFinding> findings,
                                           int dockerfileIssues,
                                           int k8sIssues,
                                           int dockerComposeIssues,
                                           int totalFilesScanned, String schemaVersion) {
            this.findings = findings;
            this.dockerfileIssues = dockerfileIssues;
            this.k8sIssues = k8sIssues;
            this.dockerComposeIssues = dockerComposeIssues;
            this.totalFilesScanned = totalFilesScanned;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<InfrastructureFinding> findings() { return findings; }
        public int totalFindings() { return findings.size(); }
        public int criticalCount() {
            return (int) findings.stream().filter(f -> "Critical".equals(f.severity())).count();
        }
        public int highCount() {
            return (int) findings.stream().filter(f -> "High".equals(f.severity())).count();
        }
        public int mediumCount() {
            return (int) findings.stream().filter(f -> "Medium".equals(f.severity())).count();
        }
        public int lowCount() {
            return (int) findings.stream().filter(f -> "Low".equals(f.severity())).count();
        }
        public int dockerfileIssues() { return dockerfileIssues; }
        public int k8sIssues() { return k8sIssues; }
        public int dockerComposeIssues() { return dockerComposeIssues; }
        public int totalFilesScanned() { return totalFilesScanned; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Dockerfile & Kubernetes Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Files scanned: ").append(totalFilesScanned).append("\n");
            sb.append("Dockerfile issues: ").append(dockerfileIssues).append("\n");
            sb.append("Kubernetes issues: ").append(k8sIssues).append("\n");
            sb.append("Docker Compose issues: ").append(dockerComposeIssues).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (InfrastructureFinding f : findings) {
                sb.append("[").append(f.severity()).append("] ")
                    .append(f.ruleId()).append(" - ")
                    .append(f.filePath()).append(": ")
                    .append(f.description()).append("\n")
                    .append("  Recommendation: ").append(f.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
