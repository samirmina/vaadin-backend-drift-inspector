package com.backendmcp.mcp;

import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class McpToolRegistryContractTest {

    @Test
    void mcpConfigClassesExpose94ToolBeans() {
        List<Class<?>> configs = List.of(
                McpToolsConfig.class, DriftConsolidatedConfig.class, OpenApiConsolidatedConfig.class,
                DataFlowToolsConfig.class, VaadinToolsConfig.class, SecurityToolsConfig.class,
                SecurityConsolidatedConfig.class, PerformanceToolsConfig.class, PipelineToolsConfig.class,
                GeneratorToolsConfig.class, GeneratorConsolidatedConfig.class, VaadinGeneratorToolsConfig.class,
                VaadinGeneratorConsolidatedConfig.class, VaadinAnalysisConsolidatedConfig.class,
                ArchUnitToolsConfig.class, ArchUnitConsolidatedConfig.class, InfrastructureConsolidatedConfig.class,
                SpringToolsConfig.class, QualityAnalyzerConsolidatedConfig.class,
                Tier1Batch1ToolsConfig.class, Tier1Batch2ToolsConfig.class, Tier2Batch3ToolsConfig.class,
                Tier2Batch4ToolsConfig.class, Tier2Batch5ToolsConfig.class, Tier2Batch6ToolsConfig.class,
                Tier3Batch1ToolsConfig.class, Tier3Batch2ToolsConfig.class, Tier3Batch3ToolsConfig.class
        );
        long toolBeans = configs.stream()
                .flatMap(c -> Arrays.stream(c.getDeclaredMethods()))
                .filter(m -> m.isAnnotationPresent(Bean.class))
                .filter(m -> ToolCallback.class.isAssignableFrom(m.getReturnType()))
                .count();
        assertEquals(94, toolBeans, "Expected 94 MCP tool bean registrations");
    }

    @Test
    void overlapToolsAreGatedByDefault() {
        List<Method> overlapBeans = List.of(
                SecurityToolsConfig.class, OpenApiConsolidatedConfig.class,
                Tier2Batch5ToolsConfig.class, Tier3Batch1ToolsConfig.class
        ).stream().flatMap(c -> Arrays.stream(c.getDeclaredMethods()))
                .filter(m -> m.isAnnotationPresent(Bean.class))
                .filter(m -> ToolCallback.class.isAssignableFrom(m.getReturnType()))
                .toList();
        // class-level gated configs
        for (Class<?> c : List.of(SecurityToolsConfig.class, OpenApiConsolidatedConfig.class,
                Tier2Batch5ToolsConfig.class, Tier3Batch1ToolsConfig.class)) {
            ConditionalOnProperty prop = c.getAnnotation(ConditionalOnProperty.class);
            assertNotNull(prop, c.getName());
            assertEquals("mcp.tools.overlap", prop.prefix());
            assertEquals("enabled", prop.name()[0].length() > 0 ? prop.name()[0] : prop.name()[0]);
            assertFalse(prop.matchIfMissing());
        }
        // method-level overlap beans
        Method generateOpenApi = Arrays.stream(GeneratorToolsConfig.class.getDeclaredMethods())
                .filter(m -> m.getName().equals("generateOpenApi")).findFirst().orElseThrow();
        ConditionalOnProperty gen = generateOpenApi.getAnnotation(ConditionalOnProperty.class);
        assertNotNull(gen);
        assertFalse(gen.matchIfMissing());
        Method testVaadinUi = Arrays.stream(InfrastructureConsolidatedConfig.class.getDeclaredMethods())
                .filter(m -> m.getName().equals("testVaadinUI")).findFirst().orElseThrow();
        ConditionalOnProperty tv = testVaadinUi.getAnnotation(ConditionalOnProperty.class);
        assertNotNull(tv);
        assertFalse(tv.matchIfMissing());
    }
}
