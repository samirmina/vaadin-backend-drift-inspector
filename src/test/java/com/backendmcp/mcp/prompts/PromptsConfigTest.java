package com.backendmcp.mcp.prompts;

import com.backendmcp.mcp.prompts.PromptsConfig;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PromptsConfigTest {

    @Test
    void testPromptsConfigConstruction() {
        PromptsConfig config = new PromptsConfig();
        assertNotNull(config);
    }

    @Test
    void testPromptTemplatesBeanReturnsNonEmptyMap() {
        PromptsConfig config = new PromptsConfig();
        Map<String, PromptsConfig.PromptTemplate> templates = config.promptTemplates();

        assertNotNull(templates);
        assertTrue(templates.size() > 0);

        // Check key templates exist
        assertTrue(templates.containsKey("analyze-drift"));
        assertTrue(templates.containsKey("security-review"));
        assertTrue(templates.containsKey("openapi-drift-review"));
        assertTrue(templates.containsKey("architecture-review"));
        assertTrue(templates.containsKey("dead-code-scan"));
    }

    @Test
    void testPromptTemplateRecord() {
        PromptsConfig.PromptArgument arg = new PromptsConfig.PromptArgument(
                "backendRoot", "Path to backend", true
        );
        assertEquals("backendRoot", arg.name());
        assertEquals("Path to backend", arg.description());
        assertTrue(arg.required());

        PromptsConfig.PromptTemplate template = new PromptsConfig.PromptTemplate(
                "test-prompt",
                "Test description",
                List.of(arg),
                "Template with {backendRoot}"
        );

        assertEquals("test-prompt", template.name());
        assertEquals("Test description", template.description());
        assertEquals(1, template.arguments().size());
        assertEquals("Template with {backendRoot}", template.bodyTemplate());
    }

    @Test
    void testPromptTemplateContentHasPlaceholders() {
        PromptsConfig.PromptTemplate template = new PromptsConfig.PromptTemplate(
                "analyze-drift",
                "Description",
                List.of(
                        new PromptsConfig.PromptArgument("backendRoot", "Path", true),
                        new PromptsConfig.PromptArgument("vaadinRoot", "Path", true)
                ),
                "Analyze {backendRoot} and {vaadinRoot}"
        );

        assertTrue(template.bodyTemplate().contains("{backendRoot}"));
        assertTrue(template.bodyTemplate().contains("{vaadinRoot}"));
    }

    @Test
    void testPromptArgumentRecord() {
        PromptsConfig.PromptArgument arg1 = new PromptsConfig.PromptArgument("x", "desc", true);
        PromptsConfig.PromptArgument arg2 = new PromptsConfig.PromptArgument("x", "desc", true);
        PromptsConfig.PromptArgument arg3 = new PromptsConfig.PromptArgument("x", "desc", false);

        assertEquals(arg1, arg2);
        assertNotEquals(arg1, arg3);
        assertEquals(arg1.hashCode(), arg2.hashCode());
    }

    @Test
    void testConfigHasConfigurationAnnotation() {
        Configuration annotation = PromptsConfig.class.getAnnotation(Configuration.class);
        assertNotNull(annotation);
    }
}
