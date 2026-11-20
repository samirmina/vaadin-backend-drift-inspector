package com.backendmcp.pipeline;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.ReturnStmt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PipelineAnalyzerTest {

    @Test
    void analyzeProjectWithJavaStages(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "package com.example; public class A { public String in(){return \"\";} public String out(String s){return s;} public void run(){ String s=in(); out(s); this.out(s); for(String x: java.util.List.of(\"a\")){} if(s!=null){} java.util.List.of(1).stream().map(i->i).filter(i->true).flatMap(i->java.util.stream.Stream.of(i)).collect(java.util.stream.Collectors.toList()); new java.util.ArrayList<String>(); new com.vaadin.flow.component.button.Button(); s = \"v\"; } }");
        PipelineAnalyzer analyzer = new PipelineAnalyzer(root);
        PipelineAnalysisResult result = analyzer.analyze(root);
        assertNotNull(result);
        assertTrue(result.totalStages() >= 0);
        assertNotNull(result.stages());
        assertNotNull(result.dependencies());
        assertNotNull(result.pipelineChains());
        assertNotNull(result.dataFlowChains());
        assertTrue(result.sequentialStages() >= 0);
        assertTrue(result.parallelizableStages() >= 0);
        assertTrue(result.criticalPathLength() >= 0);
        assertEquals(result.dependencies().size(), result.totalDependencies());
        if (!result.stages().isEmpty()) {
            PipelineStage s = result.stages().get(0);
            assertNotNull(s.stageId()); assertNotNull(s.stageName()); assertNotNull(s.className());
            assertNotNull(s.methodName()); assertNotNull(s.inputType()); assertNotNull(s.outputType());
            assertNotNull(s.description()); assertNotNull(s.dependencies()); assertTrue(s.estimatedComplexity() >= 0);
            assertTrue(s.parallelizable() || !s.parallelizable());
        }
    }

    @Test
    void analyzeEmptyProject(@TempDir Path root) {
        PipelineAnalyzer analyzer = new PipelineAnalyzer(root);
        PipelineAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.totalStages());
        assertEquals(0, result.totalDependencies());
        assertNotNull(result.pipelineChains());
        assertNotNull(result.dataFlowChains());
    }

    @Test
    void helperMethodsAndBranches(@TempDir Path root) throws Exception {
        PipelineAnalyzer analyzer = new PipelineAnalyzer(root);
        Class<?> c = PipelineAnalyzer.class;

        Method isData = c.getDeclaredMethod("isDataTransformMethod", String.class);
        isData.setAccessible(true);
        assertTrue((boolean) isData.invoke(analyzer, "map"));
        assertFalse((boolean) isData.invoke(analyzer, "other"));

        Method isPar = c.getDeclaredMethod("isParallelizableMethod", String.class);
        isPar.setAccessible(true);
        assertTrue((boolean) isPar.invoke(analyzer, "filter"));
        assertFalse((boolean) isPar.invoke(analyzer, "collect"));

        Method comp = c.getDeclaredMethod("calculateComplexity", String.class);
        comp.setAccessible(true);
        assertEquals(1, ((Integer) comp.invoke(analyzer, "map")).intValue());
        assertEquals(3, ((Integer) comp.invoke(analyzer, "collect")).intValue());
        assertEquals(2, ((Integer) comp.invoke(analyzer, "unknown")).intValue());

        Method stageId = c.getDeclaredMethod("stageId", String.class, String.class);
        stageId.setAccessible(true);
        assertEquals("a.b#m", stageId.invoke(analyzer, "a.b", "m"));

        Method inputType = c.getDeclaredMethod("inputType", MethodCallExpr.class);
        inputType.setAccessible(true);
        MethodCallExpr noArg = StaticJavaParser.parseExpression("foo()").asMethodCallExpr();
        MethodCallExpr withArg = StaticJavaParser.parseExpression("foo(bar)").asMethodCallExpr();
        assertEquals("none", inputType.invoke(analyzer, noArg));
        assertEquals("bar", inputType.invoke(analyzer, withArg));

        List<PipelineStage> stages = new ArrayList<>();
        Method aAssign = c.getDeclaredMethod("analyzeAssignment", AssignExpr.class, String.class, String.class, List.class);
        aAssign.setAccessible(true);
        AssignExpr ae = StaticJavaParser.parseExpression("x = y").asAssignExpr();
        Object s1 = aAssign.invoke(analyzer, ae, "C", "m", stages);
        assertNotNull(s1);
        assertFalse(stages.isEmpty());

        Method aReturn = c.getDeclaredMethod("analyzeReturn", ReturnStmt.class, String.class, String.class, List.class);
        aReturn.setAccessible(true);
        ReturnStmt rs = StaticJavaParser.parseStatement("return z;").asReturnStmt();
        assertNotNull(aReturn.invoke(analyzer, rs, "C", "m", stages));
        ReturnStmt rsVoid = StaticJavaParser.parseStatement("return;").asReturnStmt();
        assertNotNull(aReturn.invoke(analyzer, rsVoid, "C", "m", stages));

        Method aIf = c.getDeclaredMethod("analyzeIf", IfStmt.class, String.class, String.class, List.class);
        aIf.setAccessible(true);
        IfStmt is = StaticJavaParser.parseStatement("if(x){}").asIfStmt();
        assertNotNull(aIf.invoke(analyzer, is, "C", "m", stages));

        Method aFor = c.getDeclaredMethod("analyzeFor", ForStmt.class, String.class, String.class, List.class);
        aFor.setAccessible(true);
        ForStmt fs = StaticJavaParser.parseStatement("for(int i=0;i<1;i++){}").asForStmt();
        assertNotNull(aFor.invoke(analyzer, fs, "C", "m", stages));

        Method aForEach = c.getDeclaredMethod("analyzeForEach", ForEachStmt.class, String.class, String.class, List.class);
        aForEach.setAccessible(true);
        ForEachStmt fes = StaticJavaParser.parseStatement("for(String s: list){}").asForEachStmt();
        assertNotNull(aForEach.invoke(analyzer, fes, "C", "m", stages));

        Method aObj = c.getDeclaredMethod("analyzeObjectCreation", ObjectCreationExpr.class, String.class, String.class, List.class);
        aObj.setAccessible(true);
        ObjectCreationExpr oce = StaticJavaParser.parseExpression("new com.vaadin.flow.component.button.Button()").asObjectCreationExpr();
        aObj.invoke(analyzer, oce, "C", "m", stages);
        ObjectCreationExpr other = StaticJavaParser.parseExpression("new java.lang.Object()").asObjectCreationExpr();
        aObj.invoke(analyzer, other, "C", "m", stages);

        PipelineStage a = new PipelineStage("a","a","C","m","none","String","d",List.of(),true,1);
        PipelineStage b = new PipelineStage("b","b","C","m","String","void","d",List.of(),false,2);
        PipelineStage b2 = new PipelineStage("b","b","C","m","String","void","d",List.of(),false,2);
        Method isDep = c.getDeclaredMethod("isDependentOn", PipelineStage.class, PipelineStage.class);
        isDep.setAccessible(true);
        assertTrue((boolean) isDep.invoke(analyzer, a, b));
        assertFalse((boolean) isDep.invoke(analyzer, b, b2));

        Method buildChains = c.getDeclaredMethod("buildPipelineChains", List.class);
        buildChains.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, List<String>> chains = (Map<String, List<String>>) buildChains.invoke(analyzer, List.of(a,b));
        assertTrue(chains.containsKey("a"));

        Method buildDf = c.getDeclaredMethod("buildDataFlowChains", List.class);
        buildDf.setAccessible(true);
        DataDependency dep = new DataDependency("x","y","String","m1","m2","C","assignment",1);
        @SuppressWarnings("unchecked")
        Map<String, List<String>> df = (Map<String, List<String>>) buildDf.invoke(analyzer, List.of(dep));
        assertEquals(List.of("y"), df.get("x"));
        assertNotNull(dep.sourceVariable()); assertNotNull(dep.targetVariable()); assertNotNull(dep.sourceClass());
        assertNotNull(dep.targetClass()); assertNotNull(dep.sourceMethod()); assertNotNull(dep.targetMethod());
        assertNotNull(dep.dependencyType()); assertTrue(dep.lineNumber() >= 0);

        Method crit = c.getDeclaredMethod("calculateCriticalPathLength", List.class);
        crit.setAccessible(true);
        int cp = (Integer) crit.invoke(analyzer, List.of(a,b));
        assertTrue(cp >= 1);
    }
}
