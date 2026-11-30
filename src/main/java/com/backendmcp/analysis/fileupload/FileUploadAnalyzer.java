package com.backendmcp.analysis.fileupload;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes file upload configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing multipart configuration</li>
 *   <li>Missing max file size limit</li>
 *   <li>Missing max request size limit</li>
 *   <li>Missing temporary upload directory</li>
 *   <li>Missing file type validation</li>
 *   <li>Missing virus scanning integration</li>
 *   <li>Multipart endpoint without size validation</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class FileUploadAnalyzer {

    private static final Pattern MULTIPART_PATTERN =
        Pattern.compile("MultipartFile|@RequestPart|@ModelAttribute.*Multipart");
    private static final Pattern MAX_FILE_SIZE_PATTERN =
        Pattern.compile("spring\\.servlet\\.multipart\\.max-file-size|maxFileSize");
    private static final Pattern MAX_REQUEST_SIZE_PATTERN =
        Pattern.compile("spring\\.servlet\\.multipart\\.max-request-size|maxRequestSize");
    private static final Pattern TEMP_LOCATION_PATTERN =
        Pattern.compile("spring\\.servlet\\.multipart\\.location|location");
    private static final Pattern FILE_SIZE_VALIDATION_PATTERN =
        Pattern.compile("\\.size\\(\\)|getSize\\(\\)|ContentLength");
    private static final Pattern FILE_TYPE_VALIDATION_PATTERN =
        Pattern.compile("getContentType\\(\\)|getOriginalFilename\\(\\)|\\.endsWith\\(|\\.matches\\(");
    private static final Pattern VIRUS_SCAN_PATTERN =
        Pattern.compile("virus|clamav|scan|antivirus");
    private static final Pattern MULTIPART_CONFIG_PATTERN =
        Pattern.compile("spring\\.servlet\\.multipart");

        public FileUploadAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public FileUploadAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<FileUploadFinding> findings = new ArrayList<>();
        List<String> multipartClasses = new ArrayList<>();
        List<String> classesWithSizeValidation = new ArrayList<>();
        List<String> classesWithTypeValidation = new ArrayList<>();
        AtomicBoolean hasMultipartConfig = new AtomicBoolean(false);
        AtomicBoolean hasMaxFileSize = new AtomicBoolean(false);
        AtomicBoolean hasMaxRequestSize = new AtomicBoolean(false);
        AtomicBoolean hasTempLocation = new AtomicBoolean(false);
        AtomicBoolean hasVirusScan = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Check application config for multipart settings
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (MULTIPART_CONFIG_PATTERN.matcher(content).find()) {
                                hasMultipartConfig.set(true);
                            }
                            if (MAX_FILE_SIZE_PATTERN.matcher(content).find()) {
                                hasMaxFileSize.set(true);
                            }
                            if (MAX_REQUEST_SIZE_PATTERN.matcher(content).find()) {
                                hasMaxRequestSize.set(true);
                            }
                            if (TEMP_LOCATION_PATTERN.matcher(content).find()) {
                                hasTempLocation.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect multipart usage
                        if (MULTIPART_PATTERN.matcher(content).find()) {
                            multipartClasses.add(filePath);

                            // Check for file size validation
                            if (FILE_SIZE_VALIDATION_PATTERN.matcher(content).find()) {
                                classesWithSizeValidation.add(filePath);
                            }

                            // Check for file type validation
                            if (FILE_TYPE_VALIDATION_PATTERN.matcher(content).find()) {
                                classesWithTypeValidation.add(filePath);
                            }
                        }

                        // Detect virus scanning
                        if (VIRUS_SCAN_PATTERN.matcher(content).find()) {
                            hasVirusScan.set(true);
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing multipart config
        if (!multipartClasses.isEmpty() && !hasMultipartConfig.get()) {
            findings.add(new FileUploadFinding(
                "MISSING_MULTIPART_CONFIG",
                "High",
                backendRoot.toString(),
                "MultipartFile used but no spring.servlet.multipart configuration found",
                "Configure spring.servlet.multipart.max-file-size and max-request-size"
            ));
        }

        // Check for missing max file size
        if (hasMultipartConfig.get() && !hasMaxFileSize.get()) {
            findings.add(new FileUploadFinding(
                "MISSING_MAX_FILE_SIZE",
                "Medium",
                backendRoot.toString(),
                "No max-file-size configured for multipart uploads",
                "Set spring.servlet.multipart.max-file-size to limit upload size"
            ));
        }

        // Check for missing max request size
        if (hasMultipartConfig.get() && !hasMaxRequestSize.get()) {
            findings.add(new FileUploadFinding(
                "MISSING_MAX_REQUEST_SIZE",
                "Medium",
                backendRoot.toString(),
                "No max-request-size configured for multipart uploads",
                "Set spring.servlet.multipart.max-request-size to limit request size"
            ));
        }

        // Check for missing temp location
        if (hasMultipartConfig.get() && !hasTempLocation.get()) {
            findings.add(new FileUploadFinding(
                "MISSING_TEMP_LOCATION",
                "Low",
                backendRoot.toString(),
                "No multipart temp location configured",
                "Set spring.servlet.multipart.location for temporary file storage"
            ));
        }

        // Check for missing file size validation in multipart endpoints
        if (!multipartClasses.isEmpty() && classesWithSizeValidation.isEmpty()) {
            findings.add(new FileUploadFinding(
                "MISSING_FILE_SIZE_VALIDATION",
                "Medium",
                backendRoot.toString(),
                "Multipart endpoints accept files without size validation",
                "Validate file size before processing uploads"
            ));
        }

        // Check for missing file type validation
        if (!multipartClasses.isEmpty() && classesWithTypeValidation.isEmpty()) {
            findings.add(new FileUploadFinding(
                "MISSING_FILE_TYPE_VALIDATION",
                "Medium",
                backendRoot.toString(),
                "Multipart endpoints accept files without type validation",
                "Validate file content type and extension before processing"
            ));
        }

        // Check for missing virus scanning
        if (!multipartClasses.isEmpty() && !hasVirusScan.get()) {
            findings.add(new FileUploadFinding(
                "MISSING_VIRUS_SCANNING",
                "Low",
                backendRoot.toString(),
                "No virus scanning integration found for uploaded files",
                "Integrate antivirus scanning (e.g., ClamAV) for uploaded files"
            ));
        }

                List<FileUploadFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new FileUploadAnalysisResult(
            filteredFindings,
            multipartClasses.size(),
            classesWithSizeValidation.size(),
            classesWithTypeValidation.size(),
            hasMultipartConfig.get(),
            hasMaxFileSize.get(),
            hasMaxRequestSize.get(),
            hasTempLocation.get(),
            hasVirusScan.get()
        );
    }

    public static class FileUploadFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public FileUploadFinding(String ruleId, String severity, String filePath,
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

    public static class FileUploadAnalysisResult {
        private final List<FileUploadFinding> findings;
        private final int multipartClassCount;
        private final int classesWithSizeValidationCount;
        private final int classesWithTypeValidationCount;
        private final boolean hasMultipartConfig;
        private final boolean hasMaxFileSize;
        private final boolean hasMaxRequestSize;
        private final boolean hasTempLocation;
        private final boolean hasVirusScan;
        private final String schemaVersion;

                public FileUploadAnalysisResult(List<FileUploadFinding> findings,
                                        int multipartClassCount,
                                        int classesWithSizeValidationCount,
                                        int classesWithTypeValidationCount,
                                        boolean hasMultipartConfig,
                                        boolean hasMaxFileSize,
                                        boolean hasMaxRequestSize,
                                        boolean hasTempLocation,
                                        boolean hasVirusScan) {
            this(findings, multipartClassCount, classesWithSizeValidationCount, classesWithTypeValidationCount, hasMultipartConfig, hasMaxFileSize, hasMaxRequestSize, hasTempLocation, hasVirusScan, "2.0");
        }

        public FileUploadAnalysisResult(List<FileUploadFinding> findings,
                                        int multipartClassCount,
                                        int classesWithSizeValidationCount,
                                        int classesWithTypeValidationCount,
                                        boolean hasMultipartConfig,
                                        boolean hasMaxFileSize,
                                        boolean hasMaxRequestSize,
                                        boolean hasTempLocation,
                                        boolean hasVirusScan, String schemaVersion) {
            this.findings = findings;
            this.multipartClassCount = multipartClassCount;
            this.classesWithSizeValidationCount = classesWithSizeValidationCount;
            this.classesWithTypeValidationCount = classesWithTypeValidationCount;
            this.hasMultipartConfig = hasMultipartConfig;
            this.hasMaxFileSize = hasMaxFileSize;
            this.hasMaxRequestSize = hasMaxRequestSize;
            this.hasTempLocation = hasTempLocation;
            this.hasVirusScan = hasVirusScan;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<FileUploadFinding> findings() { return findings; }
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
        public int multipartClassCount() { return multipartClassCount; }
        public int classesWithSizeValidationCount() { return classesWithSizeValidationCount; }
        public int classesWithTypeValidationCount() { return classesWithTypeValidationCount; }
        public boolean hasMultipartConfig() { return hasMultipartConfig; }
        public boolean hasMaxFileSize() { return hasMaxFileSize; }
        public boolean hasMaxRequestSize() { return hasMaxRequestSize; }
        public boolean hasTempLocation() { return hasTempLocation; }
        public boolean hasVirusScan() { return hasVirusScan; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== File Upload Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Classes using MultipartFile: ").append(multipartClassCount).append("\n");
            sb.append("Classes with size validation: ").append(classesWithSizeValidationCount).append("\n");
            sb.append("Classes with type validation: ").append(classesWithTypeValidationCount).append("\n");
            sb.append("Has multipart config: ").append(hasMultipartConfig).append("\n");
            sb.append("Has max-file-size: ").append(hasMaxFileSize).append("\n");
            sb.append("Has max-request-size: ").append(hasMaxRequestSize).append("\n");
            sb.append("Has temp location: ").append(hasTempLocation).append("\n");
            sb.append("Has virus scanning: ").append(hasVirusScan).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (FileUploadFinding f : findings) {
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
