package com.backendmcp.mcp;
import com.backendmcp.dataflow.*;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Method;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class DataFlowToolsConfigSummaryTargetedTest {
  @Test void summaryCoversIssuesByType() throws Exception {
    DataFlowReport r = new DataFlowReport(new ArrayList<>(), new ArrayList<>());
    // use reflection to add issues/traces if possible? easier: construct via analyzer not needed; DataFlowReport has getters. Build via public ctor? check
    // fallback: create report with traces/issues using reflection on fields
    var tracesF=DataFlowReport.class.getDeclaredField("traces"); tracesF.setAccessible(true);
    var issuesF=DataFlowReport.class.getDeclaredField("issues"); issuesF.setAccessible(true);
    List<DataFlowTrace> traces=new ArrayList<>(); DataFlowTrace t=new DataFlowTrace(); t.setEndpointPath("/x"); t.setHttpMethod("GET"); t.setControllerClass("C"); t.setControllerMethod("m"); t.setServiceClass("S"); t.setServiceMethod("sm"); traces.add(t);
    tracesF.set(r,traces);
    List<DataFlowIssue> issues=new ArrayList<>(); issues.add(new DataFlowIssue(DataFlowIssueType.N_PLUS_ONE, DataFlowSeverity.HIGH, "loc1","desc1","rec1"));
    issues.add(new DataFlowIssue(DataFlowIssueType.MISSING_TRANSACTIONAL, DataFlowSeverity.CRITICAL, "loc2","desc2","rec2"));
    issuesF.set(r,issues);
    Method m=DataFlowToolsConfig.class.getDeclaredMethod("dataflowSummary", DataFlowReport.class);
    m.setAccessible(true);
    String out=(String)m.invoke(null,r);
    assertTrue(out.contains("Total traces: 1"));
    assertTrue(out.contains("Total issues: 2"));
    assertTrue(out.contains("N_PLUS_ONE")); assertTrue(out.contains("MISSING_TRANSACTIONAL"));
  }
}
