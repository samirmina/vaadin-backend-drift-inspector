package com.backendmcp.mcp.resources;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ResourcesConfigCoverageTest {

    @Test
    void templatesContainExpectedUrisAndDescriptions() {
        ResourcesConfig config = new ResourcesConfig();
        Map<String, ResourcesConfig.ResourceTemplate> templates = config.resourceTemplates();
        assertNotNull(templates);
        assertFalse(templates.isEmpty());

        String[] expected = {
                "drift://report/{backendRoot}/{vaadinRoot}",
                "drift://report/incremental/{backendRoot}/{vaadinRoot}",
                "security://findings/{backendRoot}",
                "openapi://spec/{backendRoot}",
                "openapi://drift/{backendRoot}/{vaadinRoot}",
                "navigation://report/{vaadinRoot}",
                "user-flow://graph/{vaadinRoot}",
                "capability://map/{backendRoot}/{vaadinRoot}",
                "dataflow://report/{backendRoot}/{vaadinRoot}",
                "project://structure/{projectRoot}",
                "drift://module-report/{projectRoot}/{backendModule}/{vaadinModule}",
                "capability://module-map/{projectRoot}",
                "dependency://cross-module/{projectRoot}",
                "pattern://spring-boot-vaadin/{projectRoot}",
                "pattern://microservices/{projectRoot}",
                "pattern://modular-monolith/{projectRoot}"
        };
        for (String uri : expected) {
            assertTrue(templates.containsKey(uri), "missing template: " + uri);
            ResourcesConfig.ResourceTemplate t = templates.get(uri);
            assertEquals(uri, t.uriTemplate());
            assertNotNull(t.description());
            assertFalse(t.description().isBlank());
            assertNotNull(t.contentProvider());
        }
    }

    @Test
    void providersHandleEmptyOrSimpleProjects(@TempDir Path backend, @TempDir Path vaadin, @TempDir Path project) throws Exception {
        ResourcesConfig config = new ResourcesConfig();
        Map<String, ResourcesConfig.ResourceTemplate> templates = config.resourceTemplates();

        // simple java files to allow analyzers to run without crashing
        Files.createDirectories(backend.resolve("src"));
        Files.writeString(backend.resolve("src/A.java"), "public class A {}");
        Files.createDirectories(vaadin.resolve("src"));
        Files.writeString(vaadin.resolve("src/V.java"), "public class V {}");
        Files.createDirectories(project.resolve("src"));
        Files.writeString(project.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version></project>");

        Map<String, Object> beVa = Map.of("backendRoot", backend.toString(), "vaadinRoot", vaadin.toString());
        Map<String, Object> be = Map.of("backendRoot", backend.toString());
        Map<String, Object> va = Map.of("vaadinRoot", vaadin.toString());
        Map<String, Object> pr = Map.of("projectRoot", project.toString());

        assertText(templates.get("drift://report/{backendRoot}/{vaadinRoot}").contentProvider().apply(beVa), "Drift Report");
        assertText(templates.get("drift://report/incremental/{backendRoot}/{vaadinRoot}").contentProvider().apply(beVa), "Drift Report");
        assertText(templates.get("security://findings/{backendRoot}").contentProvider().apply(be), "Security Scan Report");
        assertText(templates.get("openapi://spec/{backendRoot}").contentProvider().apply(be), "OpenAPI Specification");
        assertText(templates.get("openapi://drift/{backendRoot}/{vaadinRoot}").contentProvider().apply(beVa), "OpenAPI Drift Analysis Report");
        assertText(templates.get("navigation://report/{vaadinRoot}").contentProvider().apply(va), "Navigation Analysis Report");
        assertNotNull(templates.get("user-flow://graph/{vaadinRoot}").contentProvider().apply(va));
        assertNotNull(templates.get("capability://map/{backendRoot}/{vaadinRoot}").contentProvider().apply(beVa));
        assertText(templates.get("dataflow://report/{backendRoot}/{vaadinRoot}").contentProvider().apply(beVa), "Data Flow Analysis Report");

        // project/multi-module/pattern templates should return strings for any path
        assertNotNull(templates.get("project://structure/{projectRoot}").contentProvider().apply(pr));
        assertNotNull(templates.get("drift://module-report/{projectRoot}/{backendModule}/{vaadinModule}")
                .contentProvider().apply(Map.of("projectRoot", project.toString(), "backendModule", "backend", "vaadinModule", "frontend")));
        assertNotNull(templates.get("capability://module-map/{projectRoot}").contentProvider().apply(pr));
        assertNotNull(templates.get("dependency://cross-module/{projectRoot}").contentProvider().apply(pr));
        assertText(templates.get("pattern://spring-boot-vaadin/{projectRoot}").contentProvider().apply(pr), "Spring Boot + Vaadin Pattern Analysis");
        assertText(templates.get("pattern://microservices/{projectRoot}").contentProvider().apply(pr), "Microservices Pattern Analysis");
        assertText(templates.get("pattern://modular-monolith/{projectRoot}").contentProvider().apply(pr), "Modular Monolith Pattern Analysis");
    }

    @Test
    void unknownProjectPathsHandledGracefully(@TempDir Path missingParent) {
        ResourcesConfig config = new ResourcesConfig();
        Map<String, ResourcesConfig.ResourceTemplate> templates = config.resourceTemplates();
        Path missing = missingParent.resolve("nope");
        Map<String, Object> pr = Map.of("projectRoot", missing.toString());
        assertNotNull(templates.get("project://structure/{projectRoot}").contentProvider().apply(pr));
        assertNotNull(templates.get("capability://module-map/{projectRoot}").contentProvider().apply(pr));
        assertNotNull(templates.get("dependency://cross-module/{projectRoot}").contentProvider().apply(pr));
        assertNotNull(templates.get("drift://module-report/{projectRoot}/{backendModule}/{vaadinModule}")
                .contentProvider().apply(Map.of("projectRoot", missing.toString(), "backendModule", "b", "vaadinModule", "v")));
    }

    private static void assertText(String value, String contains) {
        assertNotNull(value, "null result for expected: " + contains);
        assertTrue(value.contains(contains), () -> "expected '" + contains + "' in: " + value);
    }
}
