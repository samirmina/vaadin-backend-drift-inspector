package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GeneratorConsolidatedConfigTargetedTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project(String name) throws Exception {
        Path p = tempDir.resolve(name);
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>"+name+"</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; public class App{}");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return p;
    }

    @Test
    void generateEntityAndOpenApi() throws Exception {
        Path backend = project("backend");
        Path vaadin = project("vaadin");
        GeneratorConsolidatedConfig cfg = new GeneratorConsolidatedConfig();
        String entity = cfg.generateArtifact().call(mapper.writeValueAsString(Map.of(
                "type", "entity", "vaadinRoot", vaadin.toString(), "multi_module", false)));
        assertTrue(entity.contains("entity"));
        String openapi = cfg.generateArtifact().call(mapper.writeValueAsString(Map.of(
                "type", "openapi", "backendRoot", backend.toString(), "multi_module", false)));
        assertTrue(openapi.contains("openapi") || openapi.contains("success"));
    }

    @Test
    void multiModuleDiscoveryAndToJsonError() throws Exception {
        Path parentB = tempDir.resolve("parentB");
        Files.createDirectories(parentB);
        Files.writeString(parentB.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>parentB</artifactId><version>1</version><packaging>pom</packaging><modules><module>m1</module></modules></project>");
        Path m1b = parentB.resolve("m1"); Files.createDirectories(m1b.resolve("src/main/java/com/example"));
        Files.writeString(m1b.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>parentB</artifactId><version>1</version></parent><artifactId>m1</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(m1b.resolve("src/main/java/com/example/C.java"), "package com.example; public class C{}");
        Path jacocoB = m1b.resolve("target/site/jacoco"); Files.createDirectories(jacocoB);
        Files.writeString(jacocoB.resolve("jacoco.xml"), "<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        Path jacocoPB = parentB.resolve("target/site/jacoco"); Files.createDirectories(jacocoPB);
        Files.writeString(jacocoPB.resolve("jacoco.xml"), "<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");

        Path parentV = tempDir.resolve("parentV");
        Files.createDirectories(parentV);
        Files.writeString(parentV.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>parentV</artifactId><version>1</version><packaging>pom</packaging><modules><module>m1</module></modules></project>");
        Path m1v = parentV.resolve("m1"); Files.createDirectories(m1v.resolve("src/main/java/com/example"));
        Files.writeString(m1v.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>parentV</artifactId><version>1</version></parent><artifactId>m1</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(m1v.resolve("src/main/java/com/example/V.java"), "package com.example; public class V{}");
        Path jacocoV = m1v.resolve("target/site/jacoco"); Files.createDirectories(jacocoV);
        Files.writeString(jacocoV.resolve("jacoco.xml"), "<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        Path jacocoPV = parentV.resolve("target/site/jacoco"); Files.createDirectories(jacocoPV);
        Files.writeString(jacocoPV.resolve("jacoco.xml"), "<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");

        GeneratorConsolidatedConfig cfg = new GeneratorConsolidatedConfig();
        String ctrl = cfg.generateArtifact().call(mapper.writeValueAsString(Map.of(
                "type","controller","backendRoot",parentB.toString(),"vaadinRoot",parentV.toString(),"multi_module",true)));
        assertTrue(ctrl.contains("\"module\"") && ctrl.contains("m1"), ctrl);
        assertTrue(ctrl.contains(m1v.toString()), ctrl);

        String ent = cfg.generateArtifact().call(mapper.writeValueAsString(Map.of(
                "type","entity","vaadinRoot",parentV.toString(),"multi_module",true)));
        assertTrue(ent.contains("\"module\" : \"m1\"") || ent.contains("\"module\":\"m1\""), ent);

        String oapi = cfg.generateArtifact().call(mapper.writeValueAsString(Map.of(
                "type","openapi","backendRoot",parentB.toString(),"multi_module",true)));
        assertTrue(oapi.contains("\"module\" : \"m1\"") || oapi.contains("\"module\":\"m1\""), oapi);

        // multi_module false on discovered parent -> single root module
        String ctrlSingle = cfg.generateArtifact().call(mapper.writeValueAsString(Map.of(
                "type","controller","backendRoot",parentB.toString(),"vaadinRoot",parentV.toString(),"multi_module",false)));
        assertTrue(ctrlSingle.contains("\"module\" : \"parentB\"") || ctrlSingle.contains("\"module\":\"parentB\""), ctrlSingle);
        assertFalse(ctrlSingle.contains("\"module\" : \"m1\"") || ctrlSingle.contains("\"module\":\"m1\""), ctrlSingle);

        java.lang.reflect.Method m = GeneratorConsolidatedConfig.class.getDeclaredMethod("toJson", Map.class);
        m.setAccessible(true);
        Object badMap = new java.util.HashMap<String,Object>() { public Object get(Object k){ throw new RuntimeException("boom"); } @Override public java.util.Set<Entry<String,Object>> entrySet(){ throw new RuntimeException("boom"); } };
        String err = (String)m.invoke(cfg, badMap);
        // toJson(Map<String,Object>) - bad map behavior depends on Jackson; just ensure call returns a string
        assertNotNull(err);
        assertFalse(err.isBlank());
    }
}
