package com.backendmcp.analysis.license;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scans project dependencies for license compliance issues.
 * <p>
 * Detects:
 * <ul>
 *   <li>Dependencies with GPL licenses</li>
 *   <li>Dependencies with unknown/missing licenses</li>
 *   <li>Dependencies with permissive licenses (MIT, Apache, BSD)</li>
 *   <li>Dependencies with LGPL licenses</li>
 *   <li>License declaration in pom.xml/build.gradle</li>
 * </ul>
 * <p>
 * Note: This performs static analysis of license declarations in build files.
 * For comprehensive license scanning, integrate with FOSSology or similar.
 * <p>
 * All detection is static source analysis.
 */
public class LicenseComplianceScanner {

    private static final Pattern GPL_PATTERN =
        Pattern.compile("(?i)gpl|general public license");
    private static final Pattern LGPL_PATTERN =
        Pattern.compile("(?i)lgpl|lesser general public license");
    private static final Pattern MIT_PATTERN =
        Pattern.compile("(?i)mit license");
    private static final Pattern APACHE_PATTERN =
        Pattern.compile("(?i)apache license");
    private static final Pattern BSD_PATTERN =
        Pattern.compile("(?i)bsd license");
    private static final Pattern LICENSE_PATTERN =
        Pattern.compile("<license>(.*?)</license>", Pattern.DOTALL);
    private static final Pattern LICENSE_NAME_PATTERN =
        Pattern.compile("<name>(.*?)</name>");
    private static final Pattern DEPENDENCY_LICENSE_PATTERN =
        Pattern.compile("(?i)license\\s*[:=]\\s*[\"']([^\"']+)[\"']");

    public LicenseComplianceAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public LicenseComplianceAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {
        List<LicenseComplianceFinding> findings = new ArrayList<>();
        List<DependencyLicenseInfo> dependencies = new ArrayList<>();
        AtomicInteger gplCount = new AtomicInteger(0);
        AtomicInteger lgplCount = new AtomicInteger(0);
        AtomicInteger mitCount = new AtomicInteger(0);
        AtomicInteger apacheCount = new AtomicInteger(0);
        AtomicInteger bsdCount = new AtomicInteger(0);
        AtomicInteger unknownLicenseCount = new AtomicInteger(0);
        AtomicInteger totalDependenciesWithLicense = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Parse Maven pom.xml for license declarations
                    if (fileName.equals("pom.xml")) {
                        try {
                            String content = Files.readString(file);
                            Matcher licenseMatcher = LICENSE_PATTERN.matcher(content);
                            while (licenseMatcher.find()) {
                                String licenseBlock = licenseMatcher.group(1);
                                Matcher nameMatcher = LICENSE_NAME_PATTERN.matcher(licenseBlock);
                                String licenseName = nameMatcher.find() ? nameMatcher.group(1) : "unknown";
                                totalDependenciesWithLicense.incrementAndGet();

                                DependencyLicenseInfo dep = new DependencyLicenseInfo(
                                    "unknown", "unknown", licenseName, "maven"
                                );
                                dependencies.add(dep);

                                // Classify license
                                if (GPL_PATTERN.matcher(licenseName).find()) {
                                    gplCount.incrementAndGet();
                                    findings.add(new LicenseComplianceFinding(
                                        "GPL_LICENSE",
                                        "High",
                                        filePath,
                                        "GPL license detected: " + licenseName,
                                        "Review GPL compliance - may require source code disclosure"
                                    ));
                                } else if (LGPL_PATTERN.matcher(licenseName).find()) {
                                    lgplCount.incrementAndGet();
                                    findings.add(new LicenseComplianceFinding(
                                        "LGPL_LICENSE",
                                        "Medium",
                                        filePath,
                                        "LGPL license detected: " + licenseName,
                                        "Review LGPL compliance - linking restrictions may apply"
                                    ));
                                } else if (MIT_PATTERN.matcher(licenseName).find()) {
                                    mitCount.incrementAndGet();
                                } else if (APACHE_PATTERN.matcher(licenseName).find()) {
                                    apacheCount.incrementAndGet();
                                } else if (BSD_PATTERN.matcher(licenseName).find()) {
                                    bsdCount.incrementAndGet();
                                } else {
                                    unknownLicenseCount.incrementAndGet();
                                    findings.add(new LicenseComplianceFinding(
                                        "UNKNOWN_LICENSE",
                                        "Low",
                                        filePath,
                                        "Unknown or unrecognized license: " + licenseName,
                                        "Review and classify license for compliance"
                                    ));
                                }
                            }
                        } catch (IOException e) {
                            // Skip unreadable files
                        }
                    }

                    // Parse Gradle build files for license declarations
                    if (fileName.equals("build.gradle") || fileName.equals("build.gradle.kts")) {
                        try {
                            String content = Files.readString(file);
                            Matcher licenseMatcher = DEPENDENCY_LICENSE_PATTERN.matcher(content);
                            while (licenseMatcher.find()) {
                                String licenseName = licenseMatcher.group(1);
                                totalDependenciesWithLicense.incrementAndGet();

                                DependencyLicenseInfo dep = new DependencyLicenseInfo(
                                    "unknown", "unknown", licenseName, "gradle"
                                );
                                dependencies.add(dep);

                                // Classify license
                                if (GPL_PATTERN.matcher(licenseName).find()) {
                                    gplCount.incrementAndGet();
                                    findings.add(new LicenseComplianceFinding(
                                        "GPL_LICENSE",
                                        "High",
                                        filePath,
                                        "GPL license detected: " + licenseName,
                                        "Review GPL compliance - may require source code disclosure"
                                    ));
                                } else if (LGPL_PATTERN.matcher(licenseName).find()) {
                                    lgplCount.incrementAndGet();
                                    findings.add(new LicenseComplianceFinding(
                                        "LGPL_LICENSE",
                                        "Medium",
                                        filePath,
                                        "LGPL license detected: " + licenseName,
                                        "Review LGPL compliance - linking restrictions may apply"
                                    ));
                                } else if (MIT_PATTERN.matcher(licenseName).find()) {
                                    mitCount.incrementAndGet();
                                } else if (APACHE_PATTERN.matcher(licenseName).find()) {
                                    apacheCount.incrementAndGet();
                                } else if (BSD_PATTERN.matcher(licenseName).find()) {
                                    bsdCount.incrementAndGet();
                                } else {
                                    unknownLicenseCount.incrementAndGet();
                                    findings.add(new LicenseComplianceFinding(
                                        "UNKNOWN_LICENSE",
                                        "Low",
                                        filePath,
                                        "Unknown or unrecognized license: " + licenseName,
                                        "Review and classify license for compliance"
                                    ));
                                }
                            }
                        } catch (IOException e) {
                            // Skip unreadable files
                        }
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        return new LicenseComplianceAnalysisResult(
            findings,
            dependencies,
            totalDependenciesWithLicense.get(),
            gplCount.get(),
            lgplCount.get(),
            mitCount.get(),
            apacheCount.get(),
            bsdCount.get(),
            unknownLicenseCount.get()
        );
    }

    public static class LicenseComplianceFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public LicenseComplianceFinding(String ruleId, String severity, String filePath,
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

    public static class DependencyLicenseInfo {
        private final String groupId;
        private final String artifactId;
        private final String licenseName;
        private final String buildSystem;

        public DependencyLicenseInfo(String groupId, String artifactId, String licenseName, String buildSystem) {
            this.groupId = groupId;
            this.artifactId = artifactId;
            this.licenseName = licenseName;
            this.buildSystem = buildSystem;
        }

        public String groupId() { return groupId; }
        public String artifactId() { return artifactId; }
        public String licenseName() { return licenseName; }
        public String buildSystem() { return buildSystem; }
    }

    public static class LicenseComplianceAnalysisResult {
        private final List<LicenseComplianceFinding> findings;
        private final List<DependencyLicenseInfo> dependencies;
        private final int totalDependenciesWithLicense;
        private final int gplCount;
        private final int lgplCount;
        private final int mitCount;
        private final int apacheCount;
        private final int bsdCount;
        private final int unknownLicenseCount;
        private final String schemaVersion;

                public LicenseComplianceAnalysisResult(List<LicenseComplianceFinding> findings,
                                               List<DependencyLicenseInfo> dependencies,
                                               int totalDependenciesWithLicense,
                                               int gplCount,
                                               int lgplCount,
                                               int mitCount,
                                               int apacheCount,
                                               int bsdCount,
                                               int unknownLicenseCount) {
            this(findings, dependencies, totalDependenciesWithLicense, gplCount, lgplCount, mitCount, apacheCount, bsdCount, unknownLicenseCount, "2.0");
        }

        public LicenseComplianceAnalysisResult(List<LicenseComplianceFinding> findings,
                                               List<DependencyLicenseInfo> dependencies,
                                               int totalDependenciesWithLicense,
                                               int gplCount,
                                               int lgplCount,
                                               int mitCount,
                                               int apacheCount,
                                               int bsdCount,
                                               int unknownLicenseCount, String schemaVersion) {
            this.findings = findings;
            this.dependencies = dependencies;
            this.totalDependenciesWithLicense = totalDependenciesWithLicense;
            this.gplCount = gplCount;
            this.lgplCount = lgplCount;
            this.mitCount = mitCount;
            this.apacheCount = apacheCount;
            this.bsdCount = bsdCount;
            this.unknownLicenseCount = unknownLicenseCount;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<LicenseComplianceFinding> findings() { return findings; }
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
        public int totalDependenciesWithLicense() { return totalDependenciesWithLicense; }
        public int gplCount() { return gplCount; }
        public int lgplCount() { return lgplCount; }
        public int mitCount() { return mitCount; }
        public int apacheCount() { return apacheCount; }
        public int bsdCount() { return bsdCount; }
        public int unknownLicenseCount() { return unknownLicenseCount; }
        public List<DependencyLicenseInfo> dependencies() { return dependencies; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== License Compliance Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Total dependencies with license: ").append(totalDependenciesWithLicense).append("\n");
            sb.append("GPL licenses: ").append(gplCount).append("\n");
            sb.append("LGPL licenses: ").append(lgplCount).append("\n");
            sb.append("MIT licenses: ").append(mitCount).append("\n");
            sb.append("Apache licenses: ").append(apacheCount).append("\n");
            sb.append("BSD licenses: ").append(bsdCount).append("\n");
            sb.append("Unknown licenses: ").append(unknownLicenseCount).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (LicenseComplianceFinding f : findings) {
                sb.append("[").append(f.severity()).append("] ")
                    .append(f.ruleId()).append(" - ")
                    .append(f.filePath()).append(": ")
                    .append(f.description()).append("\n")
                    .append("    Recommendation: ").append(f.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
