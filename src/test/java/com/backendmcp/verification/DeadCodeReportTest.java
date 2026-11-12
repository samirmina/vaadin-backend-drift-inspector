package com.backendmcp.verification;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DeadCodeReportTest {

    @Test
    void constructor_createsReportWithAllFields() {
        List<DeadClass> deadClasses = List.of(new DeadClass("com.example.A", "com.example", "A", 10, 0));
        List<DeadMethod> deadMethods = List.of(new DeadMethod("com.example.A", "methodA", "()V", 5));
        List<DeadLine> deadLines = List.of(new DeadLine("com.example.A", 10));

        DeadCodeReport report = new DeadCodeReport(
            deadClasses, deadMethods, deadLines,
            100, 90, 500, 450, 2000, 1800,
            90.0, 90.0, 90.0, null
        );

        assertThat(report.deadClasses()).isEqualTo(deadClasses);
        assertThat(report.deadMethods()).isEqualTo(deadMethods);
        assertThat(report.deadLines()).isEqualTo(deadLines);
        assertThat(report.totalClasses()).isEqualTo(100);
        assertThat(report.coveredClasses()).isEqualTo(90);
        assertThat(report.totalMethods()).isEqualTo(500);
        assertThat(report.coveredMethods()).isEqualTo(450);
        assertThat(report.totalLines()).isEqualTo(2000);
        assertThat(report.coveredLines()).isEqualTo(1800);
        assertThat(report.classCoveragePercent()).isEqualTo(90.0);
        assertThat(report.methodCoveragePercent()).isEqualTo(90.0);
        assertThat(report.lineCoveragePercent()).isEqualTo(90.0);
        assertThat(report.error()).isNull();
    }

    @Test
    void constructor_withNullLists_usesEmptyLists() {
        DeadCodeReport report = new DeadCodeReport(
            null, null, null,
            10, 5, 20, 10, 100, 50,
            50.0, 50.0, 50.0, null
        );

        assertThat(report.deadClasses()).isEmpty();
        assertThat(report.deadMethods()).isEmpty();
        assertThat(report.deadLines()).isEmpty();
    }

    @Test
    void hasError_withError_returnsTrue() {
        DeadCodeReport report = new DeadCodeReport(
            List.of(), List.of(), List.of(),
            0, 0, 0, 0, 0, 0,
            0, 0, 0, "File not found"
        );

        assertThat(report.hasError()).isTrue();
    }

    @Test
    void hasError_withoutError_returnsFalse() {
        DeadCodeReport report = new DeadCodeReport(
            List.of(), List.of(), List.of(),
            10, 5, 20, 10, 100, 50,
            50.0, 50.0, 50.0, null
        );

        assertThat(report.hasError()).isFalse();
    }

    @Test
    void deadClassCount_returnsCorrectCount() {
        DeadCodeReport report = new DeadCodeReport(
            List.of(
                new DeadClass("com.example.A", "com.example", "A", 10, 0),
                new DeadClass("com.example.B", "com.example", "B", 20, 0)
            ),
            List.of(), List.of(),
            100, 98, 500, 498, 2000, 1980,
            98.0, 99.6, 99.0, null
        );

        assertThat(report.deadClassCount()).isEqualTo(2);
    }

    @Test
    void deadMethodCount_returnsCorrectCount() {
        DeadCodeReport report = new DeadCodeReport(
            List.of(),
            List.of(
                new DeadMethod("com.example.A", "methodA", "()V", 5),
                new DeadMethod("com.example.A", "methodB", "(I)V", 10),
                new DeadMethod("com.example.B", "methodC", "()V", 3)
            ),
            List.of(),
            100, 100, 500, 497, 2000, 2000,
            100.0, 99.4, 100.0, null
        );

        assertThat(report.deadMethodCount()).isEqualTo(3);
    }

    @Test
    void deadLineCount_returnsCorrectCount() {
        DeadCodeReport report = new DeadCodeReport(
            List.of(), List.of(),
            List.of(
                new DeadLine("com.example.A", 10),
                new DeadLine("com.example.A", 20),
                new DeadLine("com.example.B", 5)
            ),
            100, 100, 500, 500, 2000, 1997,
            100.0, 100.0, 99.85, null
        );

        assertThat(report.deadLineCount()).isEqualTo(3);
    }

    @Test
    void toSummary_withError_returnsErrorMessage() {
        DeadCodeReport report = new DeadCodeReport(
            List.of(), List.of(), List.of(),
            0, 0, 0, 0, 0, 0,
            0, 0, 0, "No JaCoCo report found at: /path/to/jacoco.xml"
        );

        String summary = report.toSummary();

        assertThat(summary).contains("Error: No JaCoCo report found at: /path/to/jacoco.xml");
    }

    @Test
    void toSummary_withoutError_containsAllSections() {
        DeadCodeReport report = new DeadCodeReport(
            List.of(new DeadClass("com.example.A", "com.example", "A", 10, 0)),
            List.of(new DeadMethod("com.example.A", "methodA", "()V", 5)),
            List.of(new DeadLine("com.example.A", 10)),
            100, 99, 500, 499, 2000, 1999,
            99.0, 99.8, 99.95, null
        );

        String summary = report.toSummary();

        assertThat(summary).contains("Dead Code Detection Report");
        assertThat(summary).contains("Project: 100 classes, 500 methods, 2000 lines");
        assertThat(summary).contains("Coverage Summary:");
        assertThat(summary).contains("Class: 99.0% (99/100)");
        assertThat(summary).contains("Method: 99.8% (499/500)");
        // 99.95% rounds to 100.0% with %.1f format
        assertThat(summary).contains("Line: 100.0% (1999/2000)");
        assertThat(summary).contains("Dead Code Found:");
        assertThat(summary).contains("Dead Classes: 1");
        assertThat(summary).contains("Dead Methods: 1");
        assertThat(summary).contains("Dead Lines: 1");
        assertThat(summary).contains("Top Dead Classes:");
        assertThat(summary).contains("com.example.A (missed: 10, covered: 0)");
        assertThat(summary).contains("Top Dead Methods:");
        assertThat(summary).contains("com.example.A.methodA()V (missed: 5)");
        assertThat(summary).contains("Top Dead Lines (first 10):");
        assertThat(summary).contains("com.example.A:10");
    }

    @Test
    void toSummary_limitsToTop10() {
        List<DeadClass> manyClasses = java.util.stream.IntStream.range(0, 15)
            .mapToObj(i -> new DeadClass("com.example.Class" + i, "com.example", "Class" + i, i * 10, 0))
            .toList();

        DeadCodeReport report = new DeadCodeReport(
            manyClasses, List.of(), List.of(),
            100, 85, 500, 500, 2000, 2000,
            85.0, 100.0, 100.0, null
        );

        String summary = report.toSummary();

        // Should only show first 10
        assertThat(summary).contains("Class0");
        assertThat(summary).contains("Class9");
        assertThat(summary).doesNotContain("Class10");
    }
}