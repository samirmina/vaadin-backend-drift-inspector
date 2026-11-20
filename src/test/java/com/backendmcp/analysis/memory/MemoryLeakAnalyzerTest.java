package com.backendmcp.analysis.memory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MemoryLeakAnalyzerTest {

    @Test
    void emptyProjectProducesSafeDefaults(@TempDir Path root) {
        MemoryLeakAnalyzer analyzer = new MemoryLeakAnalyzer();
        MemoryLeakAnalyzer.MemoryLeakAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.totalFindings());
        assertEquals(0, r.threadLocalCount());
        assertEquals(0, r.staticCollectionCount());
        assertEquals(0, r.unclosedResourceCount());
        assertEquals(0, r.anonymousInnerClassCount());
        assertEquals(0, r.sessionScopeCount());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertNotNull(r.toSummary());
        assertNotNull(r.findings());
    }

    @Test
    void detectsThreadLocalStaticCollectionsResourcesAndSessionScope(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/java/com/example"));

        Files.writeString(root.resolve("src/main/java/com/example/Leaks.java"),
                "package com.example;\n" +
                "import java.io.*;\n" +
                "import java.util.*;\n" +
                "import org.springframework.web.bind.annotation.SessionAttribute;\n" +
                "public class Leaks {\n" +
                "  private static ThreadLocal<String> TL = new ThreadLocal<>();\n" +
                "  private static ArrayList CACHE = new ArrayList();\n" +
                "  @SessionAttribute\n" +
                "  public void read() throws Exception {\n" +
                "    InputStream in = new FileInputStream(\"a.txt\");\n" +
                "    in.read();\n" +
                "  }\n" +
                "  public Runnable r() { return new Runnable() { public void run() {} }; }\n" +
                "}\n");

        MemoryLeakAnalyzer analyzer = new MemoryLeakAnalyzer();
        MemoryLeakAnalyzer.MemoryLeakAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.threadLocalCount() >= 1, "thread local");
        assertTrue(r.staticCollectionCount() >= 1, "static collection");
        assertTrue(r.unclosedResourceCount() >= 1, "unclosed resource");
        assertTrue(r.anonymousInnerClassCount() >= 1, "anonymous inner class");
        assertTrue(r.sessionScopeCount() >= 1, "session scope");
        assertTrue(r.totalFindings() >= 4);
        assertTrue(r.findings().stream().anyMatch(f -> "THREAD_LOCAL_USAGE".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "STATIC_COLLECTION".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "UNCLOSED_RESOURCE".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "SESSION_SCOPE_OBJECTS".equals(f.ruleId())));
        assertTrue(r.highCount() >= 1 || r.mediumCount() >= 1 || r.lowCount() >= 1);

        String summary = r.toSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("Memory Leak Analysis Report"));
        assertTrue(summary.contains("Total findings"));
    }

    @Test
    void findingAccessors() {
        MemoryLeakAnalyzer.MemoryLeakFinding f = new MemoryLeakAnalyzer.MemoryLeakFinding("R", "High", "fp", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
    }
}
