package com.backendmcp.mcp;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class ArchUnitToolsConfigNullCategoryTest {
  @TempDir Path tempDir;
  @Test void archUnitNullCategoryBranch() throws Exception {
    Path p=tempDir.resolve("b"); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/App.java"),"package com.example; public class App{}");
    var m=ArchUnitToolsConfig.class.getDeclaredMethod("archUnit", Map.class, String.class);
    m.setAccessible(true);
    String out=(String)m.invoke(new ArchUnitToolsConfig(), Map.of("projectRoot", p.toString()), null);
    assertNotNull(out); assertFalse(out.isBlank());
  }
}
