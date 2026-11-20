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
    void findingAndResultAccessors() {
        I18nAnalyzer.I18nFinding f = new I18nAnalyzer.I18nFinding("R", "High", "fp", "desc", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("desc", f.description());
        assertEquals("rec", f.recommendation());
    }
}
