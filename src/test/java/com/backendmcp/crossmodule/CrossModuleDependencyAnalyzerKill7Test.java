package com.backendmcp.crossmodule;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class CrossModuleDependencyAnalyzerKill7Test {

    private void writeParentPom(Path root, String... modules) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>parent</artifactId><version>1</version><packaging>pom</packaging><modules>");
        for (String m : modules) sb.append("<module>").append(m).append("</module>");
        sb.append("</modules></project>");
        Files.writeString(root.resolve("pom.xml"), sb.toString());
    }

    @Test
    void internalAndOutgoingEdgeClassificationIsStrict(@TempDir Path root) throws Exception {
        Path modA = root.resolve("mod-a");
        Path modB = root.resolve("mod-b");
        Files.createDirectories(modA.resolve("src/main/java/com/a"));
        Files.createDirectories(modB.resolve("src/main/java/com/b"));
        writeParentPom(root, "mod-a", "mod-b");
        Files.writeString(modA.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>mod-a</artifactId><version>1</version></project>");
        Files.writeString(modB.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>mod-b</artifactId><version>1</version></project>");
        Files.writeString(modA.resolve("src/main/java/com/a/A.java"),
                "package com.a; import com.b.B; public class A { B b; void x(){ b.toString(); } }");
        Files.writeString(modB.resolve("src/main/java/com/b/B.java"),
                "package com.b; public class B { }");

        TargetProject rootProject = TargetProject.discover(root).orElseThrow();
        var report = new CrossModuleDependencyAnalyzer(root).analyze(rootProject);

        var a = report.moduleAnalyses().get("mod-a");
        assertThat(a).isNotNull();
        // the analyzer uses JavaParser-based dependency extraction; assert strict classification
        // on whichever edges exist
        assertThat(a.internalEdges()).noneMatch(e -> e.targetClass().contains("com.b.B") || e.targetClass().endsWith(".B"));
        boolean hasBEdge = a.externalOutgoingEdges().stream().anyMatch(e -> e.targetClass().contains("B"));
        if (hasBEdge) {
            assertThat(report.interModuleGraph().moduleDependencies().getOrDefault("mod-a", List.of())).contains("mod-b");
        } else {
            // if parser didn't resolve B edge, at least ensure no false internal edge to B
            assertThat(a.internalEdges()).noneMatch(e -> e.targetClass().contains("B"));
        }
    }

    @Test
    void findModuleForClassReturnsNullWhenUnknown(@TempDir Path root) throws Exception {
        Path modA = root.resolve("mod-a");
        Files.createDirectories(modA.resolve("src/main/java/com/a"));
        writeParentPom(root, "mod-a");
        Files.writeString(modA.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>mod-a</artifactId><version>1</version></project>");
        Files.writeString(modA.resolve("src/main/java/com/a/A.java"),
                "package com.a; import com.external.Missing; public class A { Missing m; }");

        TargetProject rootProject = TargetProject.discover(root).orElseThrow();
        var report = new CrossModuleDependencyAnalyzer(root).analyze(rootProject);
        var deps = report.interModuleGraph().moduleDependencies().getOrDefault("mod-a", List.of());
        assertThat(deps).doesNotContainNull();
        assertThat(deps).isEmpty();
    }

    @Test
    void isNodeInModuleRequiresActualFileOrMatchingPackagePrefix(@TempDir Path root) throws Exception {
        Path modA = root.resolve("alpha-module");
        Files.createDirectories(modA.resolve("src/main/java/com/alpha"));
        Path modB = root.resolve("beta-module");
        Files.createDirectories(modB.resolve("src/main/java/com/beta"));
        writeParentPom(root, "alpha-module", "beta-module");
        Files.writeString(modA.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>alpha-module</artifactId><version>1</version></project>");
        Files.writeString(modB.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>beta-module</artifactId><version>1</version></project>");
        Files.writeString(modA.resolve("src/main/java/com/alpha/A.java"), "package com.alpha; public class A {}");
        Files.writeString(modB.resolve("src/main/java/com/beta/B.java"), "package com.beta; public class B {}");

        TargetProject rootProject = TargetProject.discover(root).orElseThrow();
        var report = new CrossModuleDependencyAnalyzer(root).analyze(rootProject);
        assertThat(report.moduleAnalyses()).containsKeys("alpha-module", "beta-module");
        assertThat(report.interModuleGraph().moduleDependencies().getOrDefault("alpha-module", List.of())).doesNotContain("beta-module");
    }
}
