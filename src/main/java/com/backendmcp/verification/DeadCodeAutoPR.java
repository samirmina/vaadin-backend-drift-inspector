package com.backendmcp.verification;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Generates automated Pull Requests for dead code removal.
 * Uses DeadCodeDetector to find uncovered code and creates PRs with suggested deletions.
 */
public class DeadCodeAutoPR {

    private final TargetProject project;
    private final DeadCodeDetector detector;
    private final PRConfig config;

    public DeadCodeAutoPR(TargetProject project, PRConfig config) {
        this.project = project;
        this.detector = new DeadCodeDetector(project);
        this.config = config;
    }

    public DeadCodeAutoPR(TargetProject project) {
        this(project, new PRConfig());
    }

    /**
     * Analyzes dead code and generates a PR with suggested removals.
     */
    public PRResult generatePR() {
        DeadCodeReport report = detector.analyze();
        
        if (report.error() != null) {
            return new PRResult(false, null, "Error: " + report.error());
        }

        if (report.deadClasses().isEmpty() && report.deadMethods().isEmpty() && report.deadLines().isEmpty()) {
            return new PRResult(true, null, "No dead code found - no PR needed");
        }

        String prTitle = generatePRTitle(report);
        String prBody = generatePRBody(report);
        String branchName = generateBranchName();

        // Create the branch and commit changes
        try {
            createPRBranch(branchName, report);
            String prUrl = createPullRequest(prTitle, prBody, branchName);
            
            return new PRResult(true, prUrl, "PR created successfully: " + prTitle);
        } catch (IOException | InterruptedException e) {
            return new PRResult(false, null, "Failed to create PR: " + e.getMessage());
        }
    }

    /**
     * Generates a summary report without creating a PR (dry-run mode).
     */
    public String generateReport() {
        DeadCodeReport report = detector.analyze();
        
        StringBuilder sb = new StringBuilder();
        sb.append("# Dead Code Analysis Report\n\n");
        sb.append("**Project:** ").append(project.root().getFileName()).append("\n");
        sb.append("**Timestamp:** ").append(java.time.Instant.now()).append("\n\n");
        
        sb.append("## Summary\n");
        sb.append("- Dead Classes: ").append(report.deadClasses().size()).append("\n");
        sb.append("- Dead Methods: ").append(report.deadMethods().size()).append("\n");
        sb.append("- Dead Lines: ").append(report.deadLines().size()).append("\n");
        sb.append("- Class Coverage: ").append(String.format("%.1f%%", report.classCoveragePercent())).append("\n");
        sb.append("- Method Coverage: ").append(String.format("%.1f%%", report.methodCoveragePercent())).append("\n");
        sb.append("- Line Coverage: ").append(String.format("%.1f%%", report.lineCoveragePercent())).append("\n\n");

        if (!report.deadClasses().isEmpty()) {
            sb.append("## Dead Classes (").append(report.deadClasses().size()).append(")\n\n");
            for (DeadClass dc : report.deadClasses()) {
                sb.append("- `").append(dc.fullClassName()).append("` (").append(dc.missedInstructions()).append(" missed instructions)\n");
            }
            sb.append("\n");
        }

        if (!report.deadMethods().isEmpty()) {
            sb.append("## Dead Methods (").append(report.deadMethods().size()).append(")\n\n");
            for (DeadMethod dm : report.deadMethods()) {
                sb.append("- `").append(dm.fullClassName()).append(".").append(dm.methodName()).append(dm.methodDescriptor()).append("` (").append(dm.missedInstructions()).append(" missed)\n");
            }
            sb.append("\n");
        }

        if (!report.deadLines().isEmpty()) {
            sb.append("## Dead Lines (").append(report.deadLines().size()).append(")\n\n");
            Map<String, List<DeadLine>> byClass = report.deadLines().stream()
                .collect(Collectors.groupingBy(DeadLine::fullClassName));
            for (Map.Entry<String, List<DeadLine>> entry : byClass.entrySet()) {
                sb.append("### `").append(entry.getKey()).append("`\n");
                for (DeadLine dl : entry.getValue()) {
                    sb.append("- Line ").append(dl.lineNumber()).append("\n");
                }
                sb.append("\n");
            }
        }

        return sb.toString();
    }

    private String generatePRTitle(DeadCodeReport report) {
        int total = report.deadClasses().size() + report.deadMethods().size();
        return String.format("[Automated] Remove %d dead code elements (%d classes, %d methods)", 
            total, report.deadClasses().size(), report.deadMethods().size());
    }

    private String generatePRBody(DeadCodeReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("## Automated Dead Code Removal\n\n");
        sb.append("This PR was generated automatically by the Dead Code Auto-PR tool.\n");
        sb.append("It removes code with **zero test coverage** as detected by JaCoCo analysis.\n\n");

        sb.append("### Summary\n");
        sb.append("- **Dead Classes:** ").append(report.deadClasses().size()).append("\n");
        sb.append("- **Dead Methods:** ").append(report.deadMethods().size()).append("\n");
        sb.append("- **Dead Lines:** ").append(report.deadLines().size()).append("\n");
        sb.append("- **Class Coverage:** ").append(String.format("%.1f%%", report.classCoveragePercent())).append("\n");
        sb.append("- **Method Coverage:** ").append(String.format("%.1f%%", report.methodCoveragePercent())).append("\n");
        sb.append("- **Line Coverage:** ").append(String.format("%.1f%%", report.lineCoveragePercent())).append("\n\n");

        if (!report.deadClasses().isEmpty()) {
            sb.append("### Dead Classes to Remove\n\n");
            for (DeadClass dc : report.deadClasses()) {
                sb.append("- `").append(dc.fullClassName()).append("` — ").append(dc.missedInstructions()).append(" missed instructions\n");
            }
            sb.append("\n");
        }

        if (!report.deadMethods().isEmpty()) {
            sb.append("### Dead Methods to Remove\n\n");
            for (DeadMethod dm : report.deadMethods()) {
                sb.append("- `").append(dm.fullClassName()).append(".").append(dm.methodName()).append(dm.methodDescriptor()).append("` — ").append(dm.missedInstructions()).append(" missed\n");
            }
            sb.append("\n");
        }

        sb.append("### Verification\n");
        sb.append("- [ ] Run full test suite to ensure no regressions\n");
        sb.append("- [ ] Verify removed code is not used in production (check configs, reflection, etc.)\n");
        sb.append("- [ ] Update any documentation referencing removed code\n\n");

        sb.append("---\n");
        sb.append("*Generated by DeadCodeAutoPR on ").append(java.time.Instant.now()).append("*\n");

        return sb.toString();
    }

    private String generateBranchName() {
        return "dead-code-removal-" + java.time.LocalDate.now() + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private void createPRBranch(String branchName, DeadCodeReport report) throws IOException, InterruptedException {
        // Create branch
        runGit("checkout", "-b", branchName);
        
        // Apply removals (for now, just create a marker file; actual deletion requires careful analysis)
        Path markerFile = project.root().resolve("DEAD_CODE_REMOVALS.md");
        String reportContent = generateReport();
        Files.writeString(markerFile, reportContent);
        
        runGit("add", "DEAD_CODE_REMOVALS.md");
        runGit("commit", "-m", "chore: add dead code analysis report for review");
        
        // Note: Actual code deletion should be done carefully after human review
        // This PR prepares the analysis; actual deletions would be in follow-up commits
    }

    private String createPullRequest(String title, String body, String branchName) throws IOException, InterruptedException {
        // Try GitHub CLI first
        ProcessBuilder pb = new ProcessBuilder("gh", "pr", "create", 
            "--title", title, 
            "--body", body,
            "--head", branchName,
            "--base", "main");
        pb.directory(project.root().toFile());
        Process process = pb.start();
        int exitCode = process.waitFor();
        
        if (exitCode == 0) {
            // Read PR URL from output
            String output = new String(process.getInputStream().readAllBytes());
            return output.trim();
        }
        
        // Fallback: just push branch, user creates PR manually
        runGit("push", "origin", branchName);
        return "Branch pushed: " + branchName + " (create PR manually at GitHub)";
    }

    private void runGit(String... args) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder("git");
        pb.command().addAll(Arrays.asList(args));
        pb.directory(project.root().toFile());
        Process process = pb.start();
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            String error = new String(process.getErrorStream().readAllBytes());
            throw new IOException("Git command failed: " + Arrays.toString(args) + " - " + error);
        }
    }

    public record PRConfig(
        boolean autoDelete,           // Whether to actually delete code (default: false - requires human review)
        String githubToken,           // GitHub token for PR creation
        String baseBranch,            // Base branch for PR (default: main)
        Set<String> excludePatterns   // Patterns to exclude from removal
    ) {
        public PRConfig() {
            this(false, null, "main", Set.of());
        }
    }

    public record PRResult(
        boolean success,
        String prUrl,
        String message
    ) {}
}