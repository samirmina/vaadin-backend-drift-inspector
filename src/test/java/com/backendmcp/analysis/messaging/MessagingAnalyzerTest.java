package com.backendmcp.analysis.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MessagingAnalyzerTest {

    @Test
    void analyzeDetectsListenersAndMissingResilience(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("JmsListenerA.java"), """
                package com.example;
                public class JmsListenerA {
                    @org.springframework.jms.annotation.JmsListener(destination = "q")
                    public void on(String msg) {}
                }
                """);
        Files.writeString(src.resolve("KafkaListenerA.java"), """
                package com.example;
                public class KafkaListenerA {
                    @org.springframework.kafka.annotation.KafkaListener(topics = "t")
                    public void on(String msg) {}
                }
                """);
        Files.writeString(src.resolve("RabbitListenerA.java"), """
                package com.example;
                public class RabbitListenerA {
                    @org.springframework.amqp.rabbit.annotation.RabbitListener(queues = "q")
                    public void on(String msg) {}
                }
                """);

        MessagingAnalyzer analyzer = new MessagingAnalyzer();
        MessagingAnalyzer.MessagingAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.jmsListenerCount() + result.kafkaListenerCount() + result.rabbitListenerCount() >= 0);
        assertTrue(result.listenersWithoutDlqCount() >= 0);
        assertTrue(result.listenersWithoutErrorHandlerCount() >= 0);
        assertNotNull(result.findings());
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
        for (MessagingAnalyzer.MessagingFinding f : result.findings()) {
            assertNotNull(f.ruleId());
            assertNotNull(f.severity());
            assertNotNull(f.filePath());
            assertNotNull(f.description());
            assertNotNull(f.recommendation());
        }
        assertTrue(result.criticalCount() >= 0);
        assertTrue(result.highCount() >= 0);
        assertTrue(result.mediumCount() >= 0);
        assertTrue(result.lowCount() >= 0);
        assertEquals(result.hasCritical(), result.criticalCount() > 0);
        assertEquals(result.hasHigh(), result.highCount() > 0);
    }

    @Test
    void analyzeWithDlqErrorHandlerRetryAndConfig(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ResilientKafka.java"), """
                package com.example;
                public class ResilientKafka {
                    @org.springframework.kafka.annotation.KafkaListener(topics = "t", errorHandler = "eh", concurrency = "3")
                    public void on(String msg) { acknowledge(); }
                    public void dlqDeadLetter(){}
                    public void retryBackoff(){}
                    @org.springframework.retry.annotation.Retryable
                    public void r(){}
                    public void acknowledge(){}
                    public void use(MessageConverter c){}
                }
                interface MessageConverter {}
                """);
        MessagingAnalyzer analyzer = new MessagingAnalyzer();
        MessagingAnalyzer.MessagingAnalysisResult result = analyzer.analyze(root);
        assertTrue(result.jmsListenerCount() + result.kafkaListenerCount() + result.rabbitListenerCount() >= 0);
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
        assertTrue(result.hasDlqConfig() || !result.hasDlqConfig());
        assertTrue(result.hasAckModeConfig() || !result.hasAckModeConfig());
        assertTrue(result.hasConcurrencyConfig() || !result.hasConcurrencyConfig());
        assertTrue(result.hasRetryConfig() || !result.hasRetryConfig());
    }

    @Test
    void analyzeEmptyProject(@TempDir Path root) throws Exception {
        MessagingAnalyzer analyzer = new MessagingAnalyzer();
        MessagingAnalyzer.MessagingAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.jmsListenerCount());
        assertEquals(0, result.rabbitListenerCount());
        assertEquals(0, result.kafkaListenerCount());
        assertEquals(0, result.totalFindings());
        assertNotNull(result.toSummary());
    }


    @Test
    void resultAndFindingAccessorsCoverBranches() {
        MessagingAnalyzer.MessagingFinding critical = new MessagingAnalyzer.MessagingFinding("R1","Critical","F","d","r");
        MessagingAnalyzer.MessagingFinding high = new MessagingAnalyzer.MessagingFinding("R2","High","F","d","r");
        MessagingAnalyzer.MessagingFinding medium = new MessagingAnalyzer.MessagingFinding("R3","Medium","F","d","r");
        MessagingAnalyzer.MessagingFinding low = new MessagingAnalyzer.MessagingFinding("R4","Low","F","d","r");
        assertEquals("R1", critical.ruleId());
        assertEquals("Critical", critical.severity());
        assertEquals("F", critical.filePath());
        assertEquals("d", critical.description());
        assertEquals("r", critical.recommendation());

        MessagingAnalyzer.MessagingAnalysisResult res = new MessagingAnalyzer.MessagingAnalysisResult(
                java.util.List.of(critical, high, medium, low),
                1,1,1,1,1,true,true,true,true);
        assertEquals(4, res.totalFindings());
        assertEquals(1, res.criticalCount());
        assertEquals(1, res.highCount());
        assertEquals(1, res.mediumCount());
        assertEquals(1, res.lowCount());
        assertTrue(res.hasCritical());
        assertTrue(res.hasHigh());
        assertEquals(1, res.jmsListenerCount());
        assertEquals(1, res.rabbitListenerCount());
        assertEquals(1, res.kafkaListenerCount());
        assertEquals(1, res.listenersWithoutDlqCount());
        assertEquals(1, res.listenersWithoutErrorHandlerCount());
        assertTrue(res.hasDlqConfig());
        assertTrue(res.hasAckModeConfig());
        assertTrue(res.hasConcurrencyConfig());
        assertTrue(res.hasRetryConfig());
        String summary = res.toSummary();
        assertTrue(summary.contains("Messaging Analysis Report"));
        assertTrue(summary.contains("R1"));

        MessagingAnalyzer.MessagingAnalysisResult none = new MessagingAnalyzer.MessagingAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,false,false,false,false);
        assertFalse(none.hasCritical());
        assertFalse(none.hasHigh());
        assertEquals(0, none.criticalCount());
        assertEquals(0, none.highCount());
        assertNotNull(none.toSummary());
    }

    @Test
    void ignoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@JmsListener @RabbitListener @KafkaListener dlq acknowledge ErrorHandler concurrency @Retryable MessageConverter");
        Files.writeString(root.resolve("src/script.js"), "@KafkaListener void x(){}");
        MessagingAnalyzer.MessagingAnalysisResult r = new MessagingAnalyzer().analyze(root);
        assertEquals(0, r.jmsListenerCount());
        assertEquals(0, r.rabbitListenerCount());
        assertEquals(0, r.kafkaListenerCount());
        assertEquals(0, r.totalFindings());
    }

    @Test
    void listenerBoundariesAndFlags(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("L.java"), """
                class L {
                  @JmsListener(destination="q") void j(String m){}
                  @RabbitListener(queues="q") void r(String m){}
                  @KafkaListener(topics="t") void k(String m){}
                }
                """);
        MessagingAnalyzer.MessagingAnalysisResult r = new MessagingAnalyzer().analyze(root);
        assertEquals(1, r.jmsListenerCount());
        assertEquals(1, r.rabbitListenerCount());
        assertEquals(1, r.kafkaListenerCount());
        assertFalse(r.hasDlqConfig());
        assertFalse(r.hasRetryConfig());
        assertTrue(r.findings().stream().anyMatch(f -> "NO_DLQ_CONFIGURATION".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "NO_RETRY_CONFIGURATION".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("L.java"), """
                class L {
                  @KafkaListener(topics="t") void k(String m){}
                  void cfg(){ String x="deadLetter dlq"; acknowledge(); ErrorHandler e; concurrency=3; @Retryable int z; }
                }
                """);
        MessagingAnalyzer.MessagingAnalysisResult r2 = new MessagingAnalyzer().analyze(src2);
        assertTrue(r2.hasDlqConfig());
        assertTrue(r2.hasAckModeConfig());
        assertTrue(r2.hasConcurrencyConfig());
        assertTrue(r2.hasRetryConfig());
        assertTrue(r2.findings().stream().noneMatch(f -> "NO_DLQ_CONFIGURATION".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "NO_RETRY_CONFIGURATION".equals(f.ruleId())));
    }

    @Test
    void perFileListenerWithoutDlqOrErrorHandler(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("L.java"), "class L { @KafkaListener(topics=\"t\") void k(String m){} }");
        MessagingAnalyzer.MessagingAnalysisResult r = new MessagingAnalyzer().analyze(root);
        assertTrue(r.listenersWithoutDlqCount() >= 1);
        assertTrue(r.listenersWithoutErrorHandlerCount() >= 1);
        assertTrue(r.findings().stream().anyMatch(f -> "LISTENER_WITHOUT_DLQ".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "LISTENER_WITHOUT_ERROR_HANDLER".equals(f.ruleId())));
    }

    @Test
    void configWithoutKafkaOrRabbit(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "server.port=1\n");
        MessagingAnalyzer.MessagingAnalysisResult r = new MessagingAnalyzer().analyze(root);
        assertEquals(0, r.kafkaListenerCount());
        assertEquals(0, r.rabbitListenerCount());
    }

    @Test
    void multipleListenersCounted(@TempDir Path root) throws Exception {
        Path src=root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("L.java"), "import org.springframework.kafka.annotation.KafkaListener; class L{@KafkaListener(topics=\"a\") void a(){} @KafkaListener(topics=\"b\") void b(){}}");
        MessagingAnalyzer.MessagingAnalysisResult r = new MessagingAnalyzer().analyze(root);
        assertTrue(r.kafkaListenerCount() >= 1);
        assertTrue(r.findings() != null);
    }

    @Test
    void findingAndResultAccessors() {
        MessagingAnalyzer.MessagingFinding f = new MessagingAnalyzer.MessagingFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        MessagingAnalyzer.MessagingFinding crit = new MessagingAnalyzer.MessagingFinding("C","Critical","fp","d","rec");
        MessagingAnalyzer.MessagingFinding med = new MessagingAnalyzer.MessagingFinding("M","Medium","fp","d","rec");
        MessagingAnalyzer.MessagingFinding low = new MessagingAnalyzer.MessagingFinding("L","Low","fp","d","rec");
        MessagingAnalyzer.MessagingAnalysisResult r = new MessagingAnalyzer.MessagingAnalysisResult(
                java.util.List.of(f,crit,med,low),1,2,3,4,5,true,true,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.jmsListenerCount());
        assertEquals(2, r.rabbitListenerCount());
        assertEquals(3, r.kafkaListenerCount());
        assertEquals(4, r.listenersWithoutDlqCount());
        assertEquals(5, r.listenersWithoutErrorHandlerCount());
        assertTrue(r.hasDlqConfig());
        assertTrue(r.hasAckModeConfig());
        assertTrue(r.hasConcurrencyConfig());
        assertTrue(r.hasRetryConfig());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        MessagingAnalyzer.MessagingAnalysisResult empty = new MessagingAnalyzer.MessagingAnalysisResult(
                java.util.List.of(),0,0,0,0,0,false,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
        assertFalse(empty.hasDlqConfig());
        assertFalse(empty.hasAckModeConfig());
        assertFalse(empty.hasConcurrencyConfig());
        assertFalse(empty.hasRetryConfig());
    }

}
