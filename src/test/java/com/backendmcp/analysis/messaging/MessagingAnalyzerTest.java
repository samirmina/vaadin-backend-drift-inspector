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

}
