package com.backendmcp.report;

import com.backendmcp.model.DriftReport;
import com.backendmcp.model.MissingUiFeature;
import com.backendmcp.model.OpenApiDriftReport;
import com.backendmcp.model.OrphanedBinding;
import com.backendmcp.model.StructuralIssue;
import com.backendmcp.model.StructuralIssueType;
import com.backendmcp.model.Summary;
import com.backendmcp.security.SecurityAuthzDrift;
import com.backendmcp.security.SecurityAuthzDriftReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonReportGeneratorTest {

    @TempDir
    Path tempDir;

    @Test
    void constructor_createsObjectMapperWithIndentOutput() {
        JsonReportGenerator generator = new JsonReportGenerator();
        assertThat(generator).isNotNull();
    }

    @Test
    void generate_writesValidJsonReport() throws IOException {
        Path outputFile = tempDir.resolve("report.json");
        
        DriftReport report = new DriftReport(
            List.of(new OrphanedBinding("userField", "binder", "userId", "HIGH")),
            List.of(new MissingUiFeature("UserService", "getUser", "/api/user", "User")),
            List.of(new StructuralIssue(StructuralIssueType.MISSING_BINDER, "User", "Entity not found")),
            List.of(),
            new SecurityAuthzDriftReport(List.of()),
            List.of(),
            OpenApiDriftReport.fromDrifts(List.of()),
            new Summary(1, 1, 1, 0, 7, 10, 20, 30, 5, 3, 2, 15, "2024-01-15T10:30:00Z")
        );

        JsonReportGenerator generator = new JsonReportGenerator();
        generator.generate(report, outputFile);

        String content = Files.readString(outputFile);
        assertThat(content).contains("orphanedVaadinBindings");
        assertThat(content).contains("missingUiForBackendFeatures");
        assertThat(content).contains("structuralIssues");
        assertThat(content).contains("summary");
        assertThat(content).contains("userField");
        assertThat(content).contains("userId");
        assertThat(content).contains("HIGH");
        assertThat(content).contains("UserService");
        assertThat(content).contains("getUser");
        assertThat(content).contains("MISSING_BINDER");
        assertThat(content).contains("2024-01-15T10:30:00Z");
    }

    @Test
    void generate_writesEmptyReport() throws IOException {
        Path outputFile = tempDir.resolve("empty-report.json");
        
        DriftReport report = new DriftReport(
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            new SecurityAuthzDriftReport(List.of()),
            List.of(),
            OpenApiDriftReport.fromDrifts(List.of()),
            new Summary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "2024-01-15T10:30:00Z")
        );

        JsonReportGenerator generator = new JsonReportGenerator();
        generator.generate(report, outputFile);

        String content = Files.readString(outputFile);
        assertThat(content).contains("orphanedVaadinBindings");
        assertThat(content).contains("[ ]");
        assertThat(content).contains("missingUiForBackendFeatures");
        assertThat(content).contains("[ ]");
        assertThat(content).contains("structuralIssues");
        assertThat(content).contains("[ ]");
        assertThat(content).contains("summary");
    }

    @Test
    void generate_throwsIOExceptionWhenPathIsDirectory() throws IOException {
        Path outputDir = tempDir.resolve("report.json");
        Files.createDirectory(outputDir);

        DriftReport report = new DriftReport(
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            new SecurityAuthzDriftReport(List.of()),
            List.of(),
            OpenApiDriftReport.fromDrifts(List.of()),
            new Summary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "2024-01-15T10:30:00Z")
        );

        JsonReportGenerator generator = new JsonReportGenerator();
        assertThatThrownBy(() -> generator.generate(report, outputDir))
            .isInstanceOf(IOException.class);
    }

    @Test
    void generate_writesPrettyPrintedJson() throws IOException {
        Path outputFile = tempDir.resolve("pretty-report.json");
        
        DriftReport report = new DriftReport(
            List.of(new OrphanedBinding("field", "type", "missing", "MEDIUM")),
            List.of(),
            List.of(),
            List.of(),
            new SecurityAuthzDriftReport(List.of()),
            List.of(),
            OpenApiDriftReport.fromDrifts(List.of()),
            new Summary(1, 0, 0, 0, 5, 5, 10, 15, 2, 1, 3, 5, "2024-01-15T10:30:00Z")
        );

        JsonReportGenerator generator = new JsonReportGenerator();
        generator.generate(report, outputFile);

        String content = Files.readString(outputFile);
        assertThat(content).contains("\n");
        assertThat(content).contains("  ");
        assertThat(content).contains("field");
        assertThat(content).contains("MEDIUM");
    }

    @Test
    void generate_overwritesExistingFile() throws IOException {
        Path outputFile = tempDir.resolve("overwrite.json");
        Files.writeString(outputFile, "old content");
        
        DriftReport report = new DriftReport(
            List.of(new OrphanedBinding("new", "data", "here", "LOW")),
            List.of(),
            List.of(),
            List.of(),
            new SecurityAuthzDriftReport(List.of()),
            List.of(),
            OpenApiDriftReport.fromDrifts(List.of()),
            new Summary(1, 0, 0, 0, 5, 1, 1, 1, 1, 1, 1, 1, "2024-01-15T10:30:00Z")
        );

        JsonReportGenerator generator = new JsonReportGenerator();
        generator.generate(report, outputFile);

        String content = Files.readString(outputFile);
        assertThat(content).contains("new");
        assertThat(content).doesNotContain("old content");
    }
}