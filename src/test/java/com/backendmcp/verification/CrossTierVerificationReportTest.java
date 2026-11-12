package com.backendmcp.verification;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.DtoDefinition;
import com.backendmcp.backend.EntityField;
import com.backendmcp.backend.EnumDefinition;
import com.backendmcp.backend.RepositoryMethod;
import com.backendmcp.backend.ServiceMethod;
import com.backendmcp.vaadin.BinderUsage;
import com.backendmcp.vaadin.GridUsage;
import com.backendmcp.vaadin.NavigationItem;
import com.backendmcp.vaadin.VaadinComponent;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CrossTierVerificationReportTest {

    private ControllerEndpoint createEndpoint(String path, String method, String className) {
        return new ControllerEndpoint(
            className, "testMethod", method, path, "returnType",
            List.of(), List.of(), List.of(), "testService",
            List.of(), List.of(), null, null, List.of(), List.of()
        );
    }

    private VaadinView createView(String routePath, String viewClass) {
        return new VaadinView(
            viewClass, routePath, List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );
    }

    private BackendModel createBackendModel(List<ControllerEndpoint> endpoints) {
        return new BackendModel(endpoints, List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
    }

    private VaadinModel createVaadinModel(List<VaadinView> views) {
        return new VaadinModel(views, List.of(), List.of(), List.of(), List.of(), Map.of());
    }

    @Test
    void constructor_createsReportWithAllFields() {
        EndpointViewMapping mapping = new EndpointViewMapping(
            createEndpoint("/users", "GET", "UserController"),
            createView("/users", "UserView"),
            MappingStatus.MATCHED
        );
        VerificationIssue issue = new VerificationIssue(
            VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT,
            "Missing view",
            "/api/test",
            "GET /api/test",
            VerificationIssue.Severity.HIGH
        );
        BackendModel backendModel = createBackendModel(List.of());
        VaadinModel vaadinModel = createVaadinModel(List.of());

        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(mapping), List.of(issue), backendModel, vaadinModel
        );

        assertThat(report.mappings()).hasSize(1);
        assertThat(report.issues()).hasSize(1);
        assertThat(report.backendModel()).isEqualTo(backendModel);
        assertThat(report.vaadinModel()).isEqualTo(vaadinModel);
    }

    @Test
    void totalMappings_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(createEndpoint("/a", "GET", "A"), createView("/a", "A"), MappingStatus.MATCHED),
                new EndpointViewMapping(createEndpoint("/b", "GET", "B"), null, MappingStatus.MISSING_VIEW),
                new EndpointViewMapping(null, createView("/c", "C"), MappingStatus.MISSING_ENDPOINT),
                new EndpointViewMapping(createEndpoint("/api/d", "GET", "D"), null, MappingStatus.API_ONLY),
                new EndpointViewMapping(null, createView("/static", "Static"), MappingStatus.STATIC_VIEW)
            ),
            List.of(),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.totalMappings()).isEqualTo(5);
    }

    @Test
    void matchedCount_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(createEndpoint("/a", "GET", "A"), createView("/a", "A"), MappingStatus.MATCHED),
                new EndpointViewMapping(createEndpoint("/b", "GET", "B"), createView("/b", "B"), MappingStatus.MATCHED),
                new EndpointViewMapping(createEndpoint("/c", "GET", "C"), null, MappingStatus.MISSING_VIEW)
            ),
            List.of(),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.matchedCount()).isEqualTo(2);
    }

    @Test
    void missingViewCount_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(createEndpoint("/a", "GET", "A"), null, MappingStatus.MISSING_VIEW),
                new EndpointViewMapping(createEndpoint("/b", "GET", "B"), null, MappingStatus.MISSING_VIEW),
                new EndpointViewMapping(createEndpoint("/c", "GET", "C"), createView("/c", "C"), MappingStatus.MATCHED)
            ),
            List.of(),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.missingViewCount()).isEqualTo(2);
    }

    @Test
    void missingEndpointCount_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(null, createView("/a", "A"), MappingStatus.MISSING_ENDPOINT),
                new EndpointViewMapping(null, createView("/b", "B"), MappingStatus.MISSING_ENDPOINT),
                new EndpointViewMapping(createEndpoint("/c", "GET", "C"), createView("/c", "C"), MappingStatus.MATCHED)
            ),
            List.of(),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.missingEndpointCount()).isEqualTo(2);
    }

    @Test
    void apiOnlyCount_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(createEndpoint("/api/a", "GET", "A"), null, MappingStatus.API_ONLY),
                new EndpointViewMapping(createEndpoint("/api/b", "GET", "B"), null, MappingStatus.API_ONLY),
                new EndpointViewMapping(createEndpoint("/c", "GET", "C"), createView("/c", "C"), MappingStatus.MATCHED)
            ),
            List.of(),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.apiOnlyCount()).isEqualTo(2);
    }

    @Test
    void staticViewCount_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(null, createView("/static/a", "A"), MappingStatus.STATIC_VIEW),
                new EndpointViewMapping(null, createView("/static/b", "B"), MappingStatus.STATIC_VIEW),
                new EndpointViewMapping(createEndpoint("/c", "GET", "C"), createView("/c", "C"), MappingStatus.MATCHED)
            ),
            List.of(),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.staticViewCount()).isEqualTo(2);
    }

    @Test
    void issueCount_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(),
            List.of(
                new VerificationIssue(VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT, "msg", "loc", "det", VerificationIssue.Severity.HIGH),
                new VerificationIssue(VerificationIssue.Type.SECURITY_MISMATCH, "msg", "loc", "det", VerificationIssue.Severity.MEDIUM)
            ),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.issueCount()).isEqualTo(2);
    }

    @Test
    void criticalIssues_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(),
            List.of(
                new VerificationIssue(VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT, "msg", "loc", "det", VerificationIssue.Severity.CRITICAL),
                new VerificationIssue(VerificationIssue.Type.SECURITY_MISMATCH, "msg", "loc", "det", VerificationIssue.Severity.HIGH)
            ),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.criticalIssues()).isEqualTo(1);
    }

    @Test
    void highIssues_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(),
            List.of(
                new VerificationIssue(VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT, "msg", "loc", "det", VerificationIssue.Severity.HIGH),
                new VerificationIssue(VerificationIssue.Type.SECURITY_MISMATCH, "msg", "loc", "det", VerificationIssue.Severity.MEDIUM)
            ),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.highIssues()).isEqualTo(1);
    }

    @Test
    void mediumIssues_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(),
            List.of(
                new VerificationIssue(VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT, "msg", "loc", "det", VerificationIssue.Severity.MEDIUM),
                new VerificationIssue(VerificationIssue.Type.SECURITY_MISMATCH, "msg", "loc", "det", VerificationIssue.Severity.LOW)
            ),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.mediumIssues()).isEqualTo(1);
    }

    @Test
    void lowIssues_returnsCorrectCount() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(),
            List.of(
                new VerificationIssue(VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT, "msg", "loc", "det", VerificationIssue.Severity.LOW),
                new VerificationIssue(VerificationIssue.Type.SECURITY_MISMATCH, "msg", "loc", "det", VerificationIssue.Severity.HIGH)
            ),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.lowIssues()).isEqualTo(1);
    }

    @Test
    void matchRate_withMatches_returnsCorrectPercentage() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(createEndpoint("/a", "GET", "A"), createView("/a", "A"), MappingStatus.MATCHED),
                new EndpointViewMapping(createEndpoint("/b", "GET", "B"), createView("/b", "B"), MappingStatus.MATCHED),
                new EndpointViewMapping(createEndpoint("/api/c", "GET", "C"), null, MappingStatus.API_ONLY)
            ),
            List.of(),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        // 2 matched out of 2 (excluding API_ONLY)
        assertThat(report.matchRate()).isEqualTo(100.0);
    }

    @Test
    void matchRate_withPartialMatches_returnsCorrectPercentage() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(createEndpoint("/a", "GET", "A"), createView("/a", "A"), MappingStatus.MATCHED),
                new EndpointViewMapping(createEndpoint("/b", "GET", "B"), null, MappingStatus.MISSING_VIEW),
                new EndpointViewMapping(createEndpoint("/c", "GET", "C"), null, MappingStatus.MISSING_VIEW)
            ),
            List.of(),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        // 1 matched out of 3
        assertThat(report.matchRate()).isEqualTo(33.33333333333333);
    }

    @Test
    void matchRate_zeroTotal_returns100() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(createEndpoint("/api/a", "GET", "A"), null, MappingStatus.API_ONLY)
            ),
            List.of(),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        assertThat(report.matchRate()).isEqualTo(100.0);
    }

    @Test
    void statusDistribution_returnsCorrectMap() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(createEndpoint("/a", "GET", "A"), createView("/a", "A"), MappingStatus.MATCHED),
                new EndpointViewMapping(createEndpoint("/b", "GET", "B"), null, MappingStatus.MISSING_VIEW),
                new EndpointViewMapping(createEndpoint("/c", "GET", "C"), createView("/c", "C"), MappingStatus.MATCHED)
            ),
            List.of(),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        Map<MappingStatus, Long> dist = report.statusDistribution();

        assertThat(dist.get(MappingStatus.MATCHED)).isEqualTo(2);
        assertThat(dist.get(MappingStatus.MISSING_VIEW)).isEqualTo(1);
    }

    @Test
    void severityDistribution_returnsCorrectMap() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(),
            List.of(
                new VerificationIssue(VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT, "msg", "loc", "det", VerificationIssue.Severity.CRITICAL),
                new VerificationIssue(VerificationIssue.Type.SECURITY_MISMATCH, "msg", "loc", "det", VerificationIssue.Severity.HIGH),
                new VerificationIssue(VerificationIssue.Type.PATH_VARIABLE_MISMATCH, "msg", "loc", "det", VerificationIssue.Severity.HIGH)
            ),
            createBackendModel(List.of()),
            createVaadinModel(List.of())
        );

        Map<VerificationIssue.Severity, Long> dist = report.severityDistribution();

        assertThat(dist.get(VerificationIssue.Severity.CRITICAL)).isEqualTo(1);
        assertThat(dist.get(VerificationIssue.Severity.HIGH)).isEqualTo(2);
    }

    @Test
    void toSummary_containsExpectedSections() {
        CrossTierVerificationReport report = new CrossTierVerificationReport(
            List.of(
                new EndpointViewMapping(createEndpoint("/a", "GET", "A"), createView("/a", "A"), MappingStatus.MATCHED)
            ),
            List.of(
                new VerificationIssue(VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT, "msg", "loc", "det", VerificationIssue.Severity.HIGH)
            ),
            createBackendModel(List.of(createEndpoint("/a", "GET", "A"))),
            createVaadinModel(List.of(createView("/a", "A")))
        );

        String summary = report.toSummary();

        assertThat(summary).contains("Cross-Tier Verification Report");
        assertThat(summary).contains("Backend endpoints: 1");
        assertThat(summary).contains("Vaadin views: 1");
        assertThat(summary).contains("Mapping Status:");
        assertThat(summary).contains("Matched: 1");
        assertThat(summary).contains("Match Rate:");
        assertThat(summary).contains("Issues:");
        assertThat(summary).contains("Total: 1");
        assertThat(summary).contains("High: 1");
        assertThat(summary).contains("Top Issues:");
        assertThat(summary).contains("MISSING_VIEW_FOR_ENDPOINT");
    }
}