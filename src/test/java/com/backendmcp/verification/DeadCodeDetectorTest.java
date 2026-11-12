package com.backendmcp.verification;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class DeadCodeDetectorTest {

    @TempDir
    Path tempDir;

    @Test
    void analyze_withValidJacocoReport_returnsReport() throws IOException {
        TargetProject project = createTestProject();
        DeadCodeDetector detector = new DeadCodeDetector(project);
        DeadCodeReport report = detector.analyze();

        assertThat(report).isNotNull();
        assertThat(report.deadClasses()).isEmpty();
    }

    @Test
    void analyze_withUncoveredClass_returnsDeadClass() throws IOException {
        TargetProject project = createTestProjectWithClass("com/example/UnusedClass.java", "public class UnusedClass {}");
        writeJacocoReport(project, """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
            <report name="UnusedClass">
              <sessioninfo id="this" start="..." end="...">
                <property name="..." value="..."/>
              </sessioninfo>
              <package name="com.example">
                <class name="UnusedClass" sourcefile="UnusedClass.java">
                  <counter type="CLASS" missed="1" covered="0"/>
                  <method name="&lt;init&gt;" desc="()V">
                    <counter type="METHOD" missed="1" covered="0"/>
                    <counter type="LINE" missed="1" covered="0"/>
                  </method>
                </class>
              </package>
            </report>
            """);
        DeadCodeDetector detector = new DeadCodeDetector(project);
        DeadCodeReport report = detector.analyze();

        assertThat(report).isNotNull();
        assertThat(report.deadClasses()).hasSize(1);
        assertThat(report.deadClasses().get(0).fullClassName()).isEqualTo("com.example.UnusedClass");
    }

    @Test
    void analyze_withUncoveredMethod_returnsDeadMethod() throws IOException {
        TargetProject project = createTestProjectWithMethod("com/example/MyClass.java", "public class MyClass {\n    public void usedMethod() {}\n    public void unusedMethod() {}\n}");
        writeJacocoReport(project, """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
            <report name="MyClass">
              <sessioninfo id="this" start="..." end="...">
                <property name="..." value="..."/>
              </sessioninfo>
              <package name="com.example">
                <class name="MyClass" sourcefile="MyClass.java">
                  <counter type="CLASS" missed="0" covered="1"/>
                  <method name="usedMethod" desc="()V">
                    <counter type="METHOD" missed="0" covered="1"/>
                    <counter type="LINE" missed="0" covered="2"/>
                  </method>
                  <method name="unusedMethod" desc="()V">
                    <counter type="METHOD" missed="1" covered="0"/>
                    <counter type="LINE" missed="1" covered="0"/>
                  </method>
                </class>
              </package>
            </report>
            """);
        DeadCodeDetector detector = new DeadCodeDetector(project);
        DeadCodeReport report = detector.analyze();

        assertThat(report).isNotNull();
        assertThat(report.deadMethods()).hasSize(1);
        assertThat(report.deadMethods().get(0).methodName()).isEqualTo("unusedMethod");
    }

    @Test
    void analyze_withUncoveredLines_returnsDeadLines() throws IOException {
        TargetProject project = createTestProjectWithMethod("com/example/MyClass.java", "public class MyClass {\n    public void usedMethod() {}\n    public void unusedMethod() {\n        int unused = 1;\n    }\n}");
        writeJacocoReport(project, """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
            <report name="MyClass">
              <sessioninfo id="this" start="..." end="...">
                <property name="..." value="..."/>
              </sessioninfo>
              <package name="com.example">
                <class name="MyClass" sourcefile="MyClass.java">
                  <counter type="CLASS" missed="0" covered="1"/>
                  <method name="usedMethod" desc="()V">
                    <counter type="METHOD" missed="0" covered="1"/>
                    <counter type="LINE" missed="0" covered="2"/>
                  </method>
                  <method name="unusedMethod" desc="()V">
                    <counter type="METHOD" missed="0" covered="1"/>
                    <counter type="LINE" missed="1" covered="1"/>
                    <line nr="3" ci="0"/>
                    <line nr="4" ci="1"/>
                  </method>
                </class>
              </package>
            </report>
            """);
        DeadCodeDetector detector = new DeadCodeDetector(project);
        DeadCodeReport report = detector.analyze();

        assertThat(report).isNotNull();
        assertThat(report.deadLines()).hasSize(1);
        assertThat(report.deadLines().get(0).fullClassName()).isEqualTo("com.example.MyClass");
    }

    @Test
    void analyze_malformedXml_returnsErrorReport() throws IOException {
        TargetProject project = createTestProject();
        writeJacocoReport(project, "not xml");
        DeadCodeDetector detector = new DeadCodeDetector(project);
        DeadCodeReport report = detector.analyze();

        assertThat(report).isNotNull();
        assertThat(report.deadClasses().isEmpty());
    }

    private TargetProject createTestProject() throws IOException {
        Path projectRoot = tempDir.resolve("test-project");
        Files.createDirectories(projectRoot.resolve("src/main/java/com/example"));
        Files.writeString(projectRoot.resolve("pom.xml"), """
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.test</groupId>
                <artifactId>test-project</artifactId>
                <version>1.0.0</version>
            </project>
            """);
        return TargetProject.discover(projectRoot).orElseThrow();
    }

    private TargetProject createTestProjectWithClass(String relativePath, String content) throws IOException {
        Path projectRoot = tempDir.resolve("test-project");
        Files.createDirectories(projectRoot.resolve("src/main/java/com/example"));
        Files.writeString(projectRoot.resolve("pom.xml"), """
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.test</groupId>
                <artifactId>test-project</artifactId>
                <version>1.0.0</version>
            </project>
            """);
        Path targetFile = projectRoot.resolve(relativePath);
        Files.createDirectories(targetFile.getParent());
        Files.writeString(targetFile, content);
        return TargetProject.discover(projectRoot).orElseThrow();
    }

    private TargetProject createTestProjectWithMethod(String relativePath, String content) throws IOException {
        Path projectRoot = tempDir.resolve("test-project");
        Files.createDirectories(projectRoot.resolve("src/main/java/com/example"));
        Files.writeString(projectRoot.resolve("pom.xml"), """
            <project>
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.test</groupId>
                <artifactId>test-project</artifactId>
                <version>1.0.0</version>
            </project>
            """);
        Path targetFile = projectRoot.resolve(relativePath);
        Files.createDirectories(targetFile.getParent());
        Files.writeString(targetFile, content);
        return TargetProject.discover(projectRoot).orElseThrow();
    }

    private void writeJacocoReport(TargetProject project, String content) throws IOException {
        Path jacocoDir = project.root().resolve("target/site/jacoco");
        Files.createDirectories(jacocoDir);
        Files.writeString(jacocoDir.resolve("jacoco.xml"), content);
    }
}
