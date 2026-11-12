package com.backendmcp.property;

import com.backendmcp.model.DriftReport;
import com.backendmcp.model.MissingUiFeature;
import com.backendmcp.model.OrphanedBinding;
import com.backendmcp.model.StructuralIssue;
import com.backendmcp.model.StructuralIssueType;
import com.backendmcp.model.Summary;
import net.jqwik.api.*;
import org.assertj.core.api.Assertions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property-based tests for DriftReport.
 */
class DriftReportPropertyTest {

    @Property
    void driftReport_constructor_shouldPreserveAllLists(@ForAll("orphanedBindings") List<OrphanedBinding> orphaned,
                                                         @ForAll("missingUiFeatures") List<MissingUiFeature> missing,
                                                         @ForAll("structuralIssues") List<StructuralIssue> structural) {
        Summary summary = new Summary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "Test");
        DriftReport report = new DriftReport(orphaned, missing, structural, 
            List.of(), null, List.of(), null, summary);
        
        assertThat(report.orphanedVaadinBindings()).isEqualTo(orphaned);
        assertThat(report.missingUiForBackendFeatures()).isEqualTo(missing);
        assertThat(report.structuralIssues()).isEqualTo(structural);
    }

    @Property
    void driftReport_summary_shouldNotBeNull(@ForAll("orphanedBindings") List<OrphanedBinding> orphaned,
                                              @ForAll("missingUiFeatures") List<MissingUiFeature> missing,
                                              @ForAll("structuralIssues") List<StructuralIssue> structural) {
        Summary summary = new Summary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "Test");
        DriftReport report = new DriftReport(orphaned, missing, structural,
            List.of(), null, List.of(), null, summary);
        
        assertThat(report.summary()).isNotNull();
    }

    @Provide
    Arbitrary<List<OrphanedBinding>> orphanedBindings() {
        return Combinators.combine(
                Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(20),
                Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(20),
                Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(50),
                Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(100)
            ).as((cn, fn, pp, r) -> new OrphanedBinding(cn, fn, pp, r))
            .list().ofMaxSize(5);
    }

    @Provide
    Arbitrary<List<MissingUiFeature>> missingUiFeatures() {
        return Combinators.combine(
                Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(20),
                Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(10),
                Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(30),
                Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(100)
            ).as((ep, hm, cn, r) -> new MissingUiFeature(ep, hm, cn, r))
            .list().ofMaxSize(5);
    }

    @Provide
    Arbitrary<List<StructuralIssue>> structuralIssues() {
        return Combinators.combine(
                Arbitraries.oneOf(
                    Arbitraries.just(StructuralIssueType.EMPTY_GRID),
                    Arbitraries.just(StructuralIssueType.MISSING_BINDER),
                    Arbitraries.just(StructuralIssueType.UNUSED_COMPONENT),
                    Arbitraries.just(StructuralIssueType.MISSING_ROUTE)
                ),
                Arbitraries.strings().withCharRange('a', 'z').ofMinLength(10).ofMaxLength(200),
                Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(50),
                Arbitraries.oneOf(
                    Arbitraries.just("ERROR"),
                    Arbitraries.just("WARNING"),
                    Arbitraries.just("INFO")
                )
            ).as((t, m, e, s) -> new StructuralIssue(t, m, e + " [" + s + "]"))
            .list().ofMaxSize(5);
    }
}