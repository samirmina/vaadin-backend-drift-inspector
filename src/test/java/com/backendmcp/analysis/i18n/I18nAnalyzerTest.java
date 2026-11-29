package com.backendmcp.analysis.i18n;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class I18nAnalyzerTest {

    @Test
    void emptyProjectProducesSafeDefaults(@TempDir Path root) {
        I18nAnalyzer analyzer = new I18nAnalyzer();
        I18nAnalyzer.I18nAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.totalFindings());
        assertEquals(0, r.classesWithMessageSourceCount());
        assertEquals(0, r.classesUsingGetMessageCount());
        assertEquals(0, r.hardcodedStringFileCount());
        assertEquals(0, r.propertiesFileCount());
        assertFalse(r.hasMessageSourceBean());
        assertFalse(r.hasMessageConfig());
        assertFalse(r.hasDefaultMessages());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertNotNull(r.toSummary());
        assertNotNull(r.findings());
    }

    @Test
    void detectsMessageSourceUsageHardcodedStringsAndProperties(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/java/com/example"));
        Files.createDirectories(root.resolve("src/main/resources"));

        Files.writeString(root.resolve("src/main/java/com/example/I18nConfig.java"),
                "package com.example;\n" +
                "import org.springframework.context.MessageSource;\n" +
                "import org.springframework.context.annotation.Bean;\n" +
                "import org.springframework.context.annotation.Configuration;\n" +
                "import org.springframework.context.support.ReloadableResourceBundleMessageSource;\n" +
                "@Configuration\n" +
                "public class I18nConfig {\n" +
                "  @Bean\n" +
                "  public MessageSource messageSource() {\n" +
                "    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();\n" +
                "    return ms;\n" +
                "  }\n" +
                "}\n");

        Files.writeString(root.resolve("src/main/java/com/example/GreetingController.java"),
                "package com.example;\n" +
                "import org.springframework.context.MessageSource;\n" +
                "public class GreetingController {\n" +
                "  private final MessageSource messageSource;\n" +
                "  public GreetingController(MessageSource messageSource) { this.messageSource = messageSource; }\n" +
                "  public String hi() {\n" +
                "    String title = \"Welcome to our application home\";\n" +
                "    return messageSource.getMessage(\"greeting\", null, null);\n" +
                "  }\n" +
                "}\n");

        Files.writeString(root.resolve("src/main/resources/messages.properties"), "greeting=Hi\n");
        Files.writeString(root.resolve("src/main/resources/messages_fr.properties"), "greeting=Bonjour\n");
        Files.writeString(root.resolve("src/main/resources/application.properties"), "spring.messages.basename=messages\n");

        I18nAnalyzer analyzer = new I18nAnalyzer();
        I18nAnalyzer.I18nAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.classesWithMessageSourceCount() >= 2);
        assertTrue(r.classesUsingGetMessageCount() >= 1);
        assertTrue(r.hardcodedStringFileCount() >= 1);
        assertEquals(2, r.propertiesFileCount());
        assertTrue(r.hasMessageSourceBean());
        assertTrue(r.hasMessageConfig());
        assertTrue(r.hasDefaultMessages());
        assertTrue(r.totalFindings() >= 1, "expected hardcoded string finding");

        String summary = r.toSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("Internationalization"));
        assertTrue(summary.contains("Total findings"));

        I18nAnalyzer.I18nFinding any = r.findings().stream().findFirst().orElse(null);
        assertNotNull(any);
        assertNotNull(any.ruleId());
        assertNotNull(any.severity());
        assertNotNull(any.filePath());
        assertNotNull(any.description());
        assertNotNull(any.recommendation());
    }

    @Test
    void reportsMissingBeanConfigAndDefaultMessages(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/java/com/example"));
        Files.createDirectories(root.resolve("src/main/resources"));

        Files.writeString(root.resolve("src/main/java/com/example/MsgUser.java"),
                "package com.example;\n" +
                "import org.springframework.context.MessageSource;\n" +
                "public class MsgUser {\n" +
                "  private MessageSource messageSource;\n" +
                "}\n");

        Files.writeString(root.resolve("src/main/resources/messages_de.properties"), "hello=Hallo\n");

        I18nAnalyzer analyzer = new I18nAnalyzer();
        I18nAnalyzer.I18nAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.classesWithMessageSourceCount() >= 1);
        assertFalse(r.hasMessageSourceBean());
        assertEquals(1, r.propertiesFileCount());
        assertFalse(r.hasDefaultMessages());
        assertFalse(r.hasMessageConfig());

        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_MESSAGE_SOURCE_BEAN".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_DEFAULT_MESSAGES".equals(f.ruleId())));
        assertTrue(r.highCount() >= 1 || r.mediumCount() >= 1);
    }

    @Test
    void configFileAndPropertiesBoundaries(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/resources"));
        Files.writeString(root.resolve("src/main/resources/messages_fr.properties"), "hello=Bonjour\n");
        Files.writeString(root.resolve("src/main/resources/application.yml"), "spring.messages.basename: messages\n");
        I18nAnalyzer.I18nAnalysisResult r1 = new I18nAnalyzer().analyze(root);
        assertTrue(r1.hasMessageConfig());
        assertFalse(r1.findings().stream().anyMatch(f -> "MISSING_MESSAGE_CONFIG".equals(f.ruleId())));
        assertTrue(r1.findings().stream().anyMatch(f -> "MISSING_DEFAULT_MESSAGES".equals(f.ruleId())));

        Path root2 = root.resolve("p2");
        Files.createDirectories(root2.resolve("src/main/resources"));
        Files.writeString(root2.resolve("src/main/resources/messages.properties"), "hello=Hello\n");
        Files.writeString(root2.resolve("src/main/resources/application.properties"), "server.port=8080\n");
        I18nAnalyzer.I18nAnalysisResult r2 = new I18nAnalyzer().analyze(root2);
        assertFalse(r2.hasMessageConfig());
        assertTrue(r2.findings().stream().anyMatch(f -> "MISSING_MESSAGE_CONFIG".equals(f.ruleId())));

        Path root3 = root.resolve("p3");
        Files.createDirectories(root3.resolve("src/main/resources"));
        Files.writeString(root3.resolve("src/main/resources/application.yaml"), "spring.messages.basename: messages\n");
        I18nAnalyzer.I18nAnalysisResult r3 = new I18nAnalyzer().analyze(root3);
        assertTrue(r3.hasMessageConfig());
        assertEquals(0, r3.propertiesFileCount());
        assertFalse(r3.findings().stream().anyMatch(f -> "MISSING_MESSAGE_CONFIG".equals(f.ruleId())));

        Path root4 = root.resolve("p4");
        Files.createDirectories(root4.resolve("src/main/resources"));
        Files.writeString(root4.resolve("src/main/resources/other.properties"), "spring.messages.basename=messages\n");
        Files.writeString(root4.resolve("src/main/resources/messages_en.properties"), "hello=Hello\n");
        I18nAnalyzer.I18nAnalysisResult r4 = new I18nAnalyzer().analyze(root4);
        assertFalse(r4.hasMessageConfig());
        assertTrue(r4.findings().stream().anyMatch(f -> "MISSING_MESSAGE_CONFIG".equals(f.ruleId())));
    }

    @Test
    void messageSourceBeanAndGetMessageBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "class Cfg { @Bean void b(){} MessageSource m; }");
        I18nAnalyzer.I18nAnalysisResult r = new I18nAnalyzer().analyze(root);
        assertTrue(r.hasMessageSourceBean());
        assertEquals(1, r.classesWithMessageSourceCount());
        assertEquals(0, r.classesUsingGetMessageCount());

        Path root2 = root.resolve("p2");
        Files.createDirectories(root2.resolve("src/main/java/com/example"));
        Files.writeString(root2.resolve("U.java"), "class U { MessageSource m; void x(){ messageSource.getMessage(\"k\",null,null); } }");
        I18nAnalyzer.I18nAnalysisResult r2 = new I18nAnalyzer().analyze(root2);
        assertFalse(r2.hasMessageSourceBean());
        assertEquals(1, r2.classesWithMessageSourceCount());
        assertEquals(1, r2.classesUsingGetMessageCount());
        assertTrue(r2.findings().stream().anyMatch(f -> "MISSING_MESSAGE_SOURCE_BEAN".equals(f.ruleId())));
    }

    @Test
    void findingAndResultAccessors() {
        I18nAnalyzer.I18nFinding f = new I18nAnalyzer.I18nFinding("R", "High", "fp", "desc", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("desc", f.description());
        assertEquals("rec", f.recommendation());
        I18nAnalyzer.I18nFinding crit = new I18nAnalyzer.I18nFinding("C","Critical","fp","d","rec");
        I18nAnalyzer.I18nFinding med = new I18nAnalyzer.I18nFinding("M","Medium","fp","d","rec");
        I18nAnalyzer.I18nFinding low = new I18nAnalyzer.I18nFinding("L","Low","fp","d","rec");
        I18nAnalyzer.I18nAnalysisResult r = new I18nAnalyzer.I18nAnalysisResult(
                java.util.List.of(f, crit, med, low), 1,2,3,4,true,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.classesWithMessageSourceCount());
        assertEquals(2, r.classesUsingGetMessageCount());
        assertEquals(3, r.hardcodedStringFileCount());
        assertEquals(4, r.propertiesFileCount());
        assertTrue(r.hasMessageSourceBean());
        assertTrue(r.hasMessageConfig());
        assertTrue(r.hasDefaultMessages());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        I18nAnalyzer.I18nAnalysisResult empty = new I18nAnalyzer.I18nAnalysisResult(
                java.util.List.of(), 0,0,0,0,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }
}
