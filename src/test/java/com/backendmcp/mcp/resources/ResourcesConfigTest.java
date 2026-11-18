package com.backendmcp.mcp.resources;

import com.backendmcp.mcp.resources.ResourcesConfig;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ResourcesConfigTest {

    @Test
    void testResourcesConfigConstruction() {
        ResourcesConfig config = new ResourcesConfig();
        assertNotNull(config);
    }

    @Test
    void testResourceTemplatesBeanReturnsNonEmptyMap() {
        ResourcesConfig config = new ResourcesConfig();
        Map<String, ResourcesConfig.ResourceTemplate> templates = config.resourceTemplates();

        assertNotNull(templates);
        assertTrue(templates.size() > 0);

        // Check key templates exist
        assertTrue(templates.containsKey("drift://report/{backendRoot}/{vaadinRoot}"));
        assertTrue(templates.containsKey("security://findings/{backendRoot}"));
        assertTrue(templates.containsKey("openapi://spec/{backendRoot}"));
        assertTrue(templates.containsKey("openapi://drift/{backendRoot}/{vaadinRoot}"));
        assertTrue(templates.containsKey("navigation://report/{vaadinRoot}"));
        assertTrue(templates.containsKey("user-flow://graph/{vaadinRoot}"));
        assertTrue(templates.containsKey("capability://map/{backendRoot}/{vaadinRoot}"));
        assertTrue(templates.containsKey("dataflow://report/{backendRoot}/{vaadinRoot}"));
    }

    @Test
    void testResourceTemplateRecord() {
        ResourcesConfig.ResourceTemplate template = new ResourcesConfig.ResourceTemplate(
                "drift://report/{backendRoot}/{vaadinRoot}",
                "Test description",
                args -> "test result"
        );

        assertEquals("drift://report/{backendRoot}/{vaadinRoot}", template.uriTemplate());
        assertEquals("Test description", template.description());
        assertNotNull(template.contentProvider());
    }

    @Test
    void testResourceTemplateContentProviderWorks() {
        ResourcesConfig.ResourceTemplate template = new ResourcesConfig.ResourceTemplate(
                "test://{param}",
                "Test",
                args -> "result: " + args.get("param")
        );

        String result = template.contentProvider().apply(Map.of("param", "hello"));
        assertEquals("result: hello", result);
    }

    @Test
    void testConfigHasConfigurationAnnotation() {
        Configuration annotation = ResourcesConfig.class.getAnnotation(Configuration.class);
        assertNotNull(annotation);
    }
}
