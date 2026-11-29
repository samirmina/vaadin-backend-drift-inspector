package com.backendmcp.mcp;
import com.backendmcp.dependency.*;
import com.backendmcp.pipeline.*;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Method;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class PipelineToolsConfigSummaryTargetedTest {
  @Test void dependencySummaryCoversBranches() throws Exception {
    DependencyModel m=new DependencyModel(
      List.of(new DependencyNode("A","com.example","class",List.of(),List.of(),List.of(),1,2), new DependencyNode("B","com.example","class",List.of(),List.of(),List.of(),0,1)),
      List.of(new DependencyEdge("A","B","m","n","field",1)),
      2,1,1,0,
      new LinkedHashMap<>(Map.of("A", List.of("A","B","A"))));
    Method meth=PipelineToolsConfig.class.getDeclaredMethod("dependencySummary", DependencyModel.class);
    meth.setAccessible(true);
    String out=(String)meth.invoke(null,m);
    assertTrue(out.contains("Total Classes: 2"));
    assertTrue(out.contains("Nodes:"));
    assertTrue(out.contains("class: A (1 methods, 2 fields)"));
    assertTrue(out.contains("class: B (0 methods, 1 fields)"));
    assertTrue(out.contains("Dependencies:"));
    assertTrue(out.contains("A -> B (field)"));
    assertTrue(out.contains("Cycles:"));
    assertTrue(out.contains("A -> A -> B -> A"));
  }
  @Test void pipelineSummaryCoversBranches() throws Exception {
    PipelineAnalysisResult r=new PipelineAnalysisResult(
      List.of(new PipelineStage("s1","n1","C","m","I","O","desc",List.of(),true,1), new PipelineStage("s2","n2","C2","m2","O","R","desc2",List.of("s1"),false,2)),
      List.of(new DataDependency("v1","v2","C","C2","m","m2","direct",7)),
      2,1,1,1,2,
      new LinkedHashMap<>(Map.of("s1",List.of("s1","s2"))),
      new LinkedHashMap<>(Map.of("v1",List.of("v1","v2"))));
    Method meth=PipelineToolsConfig.class.getDeclaredMethod("pipelineSummary", PipelineAnalysisResult.class);
    meth.setAccessible(true);
    String out=(String)meth.invoke(null,r);
    assertTrue(out.contains("Total Stages: 2"));
    assertTrue(out.contains("Pipeline Stages:"));
    assertTrue(out.contains("s1: n1 [C#m] input=I, output=O, parallelizable=true, complexity=1"));
    assertTrue(out.contains("s2: n2 [C2#m2] input=O, output=R, parallelizable=false, complexity=2"));
    assertTrue(out.contains("Data Dependencies:"));
    assertTrue(out.contains("v1 -> v2 [C#m] -> [C2#m2] (direct)"));
    assertTrue(out.contains("Pipeline Chains:"));
    assertTrue(out.contains("s1 -> s1 -> s2"));
    assertTrue(out.contains("Data Flow Chains:"));
    assertTrue(out.contains("v1 -> v1 -> v2"));
  }
}
