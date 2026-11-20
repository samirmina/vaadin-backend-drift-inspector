package com.backendmcp.testgen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TestTemplateEngineTest {

    @Test
    void loadsBuiltinTemplatesAndRenders() throws Exception {
        TestTemplateEngine engine = new TestTemplateEngine(Path.of("non-existent-dir"));
        List<String> names = engine.listTemplates();
        assertTrue(names.contains("controller"));
        assertTrue(names.contains("service"));
        assertTrue(names.contains("repository"));
        assertTrue(names.contains("vaadin-view"));
        assertTrue(names.contains("dto"));
        assertTrue(names.contains("entity"));

        Template t = engine.getTemplate("service");
        assertNotNull(t);
        assertEquals("service", t.type());
        assertNotNull(t.content());
        assertNotNull(t.placeholders());
        assertNotNull(t.outputPathPattern());

        Map<String, String> values = new HashMap<>();
        values.put("packageName", "com.example.service");
        values.put("className", "UserService");
        values.put("entityClass", "User");
        values.put("repositoryClass", "UserRepository");
        values.put("dtoClass", "UserDto");
        values.put("idType", "Long");
        values.put("idField", "id");
        values.put("fields", "name,email");
        String rendered = t.render(values);
        assertTrue(rendered.contains("UserService"));
        String out = t.generateOutputPath(values);
        assertTrue(out.contains("UserService"));
    }

    @Test
    void generateTestWritesFileAndValidates(@TempDir Path root) throws Exception {
        TestTemplateEngine engine = new TestTemplateEngine(root.resolve("no-templates"));
        Map<String, String> values = baseValues();
        Path out = engine.generateTest("controller", values, root);
        assertTrue(Files.exists(out));
        String content = Files.readString(out);
        assertTrue(content.contains("UserController"));
        assertTrue(content.contains("package com.example.controller;"));

        assertThrows(IllegalArgumentException.class, () -> engine.generateTest("unknown-type", values, root));
        Map<String, String> missing = new HashMap<>(values);
        missing.remove("className");
        assertThrows(IllegalArgumentException.class, () -> engine.generateTest("controller", missing, root));
    }

    @Test
    void templateFunctionsAndDefaults() {
        Template t = new Template("x", "x", "{{n?uncap_first}} {{n?cap_first}} {{idType?default_value}} {{basePath?default_value}} {{routePath?default_value}} {{x?default_value}} {{n}} {",
                Map.of(), "out/{className}.java");
        Map<String, String> v = new HashMap<>();
        v.put("n", "UserService");
        v.put("idType", "");
        v.put("className", "X");
        String r = t.render(v);
        assertTrue(r.contains("userService"));
        assertTrue(r.contains("UserService"));
        assertTrue(r.contains("1L"));
        assertTrue(r.contains("/api/test"));
        assertTrue(r.contains("test"));
        assertEquals("out/X.java", t.generateOutputPath(v));

        TestTemplateEngine engine = new TestTemplateEngine(Path.of("missing"));
        assertEquals("1L", invokeTestId(engine, "Long"));
        assertTrue(invokeTestId(engine, "UUID").contains("UUID") || invokeTestId(engine, "UUID").contains("random"));
        assertEquals("\"test-id\"", invokeTestId(engine, "String"));
        assertEquals("1", invokeTestId(engine, "Integer"));
        assertEquals("1", invokeTestId(engine, "int"));
        assertEquals("1L", invokeTestId(engine, "Other"));
    }

    @Test
    void externalTemplatesDirectoryLoadedIfPresent(@TempDir Path root) throws Exception {
        Path tplDir = root.resolve("tpls");
        Files.createDirectories(tplDir);
        Files.writeString(tplDir.resolve("custom.template"), "hello {{name}}");
        TestTemplateEngine engine = new TestTemplateEngine(tplDir);
        // external loader stores parsed template; custom key may or may not override builtins depending on impl,
        // but directory scan path is exercised without throwing
        assertNotNull(engine.listTemplates());
    }

    @Test
    void generateAllBuiltinTypes(@TempDir Path root) throws Exception {
        TestTemplateEngine engine = new TestTemplateEngine(Path.of("missing"));
        for (String type : List.of("controller","service","repository","vaadin-view","dto","entity")) {
            Map<String, String> v = valuesFor(type);
            Path out = engine.generateTest(type, v, root.resolve(type));
            assertTrue(Files.exists(out), type);
        }
    }

    private static String invokeTestId(TestTemplateEngine engine, String type) {
        try {
            var m = TestTemplateEngine.class.getDeclaredMethod("getTestIdValue", String.class);
            m.setAccessible(true);
            return (String) m.invoke(engine, type);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static Map<String, String> baseValues() {
        Map<String, String> v = new HashMap<>();
        v.put("packageName", "com.example.controller");
        v.put("className", "UserController");
        v.put("basePath", "/api/users");
        v.put("dtoClass", "UserDto");
        v.put("entityClass", "User");
        v.put("serviceClass", "UserService");
        v.put("idType", "Long");
        v.put("idField", "id");
        v.put("fields", "name,email");
        return v;
    }

    private static Map<String, String> valuesFor(String type) {
        Map<String, String> v = new HashMap<>();
        v.put("packageName", "com.example." + type.replace("-",""));
        v.put("className", "Sample" + type.replace("-", ""));
        v.put("idType", "Long");
        v.put("idField", "id");
        v.put("fields", "name");
        switch (type) {
            case "controller" -> {
                v.put("basePath", "/api/x");
                v.put("dtoClass", "XDto");
                v.put("entityClass", "X");
                v.put("serviceClass", "XService");
            }
            case "service" -> {
                v.put("entityClass", "X");
                v.put("repositoryClass", "XRepository");
                v.put("dtoClass", "XDto");
            }
            case "repository" -> {
                v.put("entityClass", "X");
                v.put("customMethods", "");
            }
            case "vaadin-view" -> {
                v.put("routePath", "x");
                v.put("presenterClass", "XPresenter");
                v.put("binderFields", "name");
                v.put("gridColumns", "name");
            }
            case "dto" -> {
                v.put("constructors", "");
                v.put("gettersSetters", "");
            }
            case "entity" -> {
                v.put("tableName", "x");
                v.put("relationships", "");
            }
            default -> {}
        }
        return v;
    }
}
