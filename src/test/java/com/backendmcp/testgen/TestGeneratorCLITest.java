package com.backendmcp.testgen;

import com.backendmcp.testgen.TestGeneratorCLI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class TestGeneratorCLITest {

    @TempDir
    Path tempDir;

    @Test
    void generateControllerTest_shouldCreateTestFile() throws Exception {
        TestGeneratorCLI cli = new TestGeneratorCLI();
        cli.templateType = "controller";
        cli.className = "UserController";
        cli.packageName = "com.example.controller";
        cli.basePath = "/api/users";
        cli.dtoClass = "UserDto";
        cli.entityClass = "User";
        cli.serviceClass = "UserService";
        cli.idType = "Long";
        cli.idField = "id";
        cli.fields = "name, email";
        Path outputDir = tempDir.resolve("output");
        cli.outputRoot = outputDir;

        int result = cli.call();

        assertThat(result).isEqualTo(0);
        Path generatedFile = outputDir.resolve("src/test/java/com/example/controller/UserControllerTest.java");
        assertThat(generatedFile).exists();
        String content = Files.readString(generatedFile);
        assertThat(content).contains("UserControllerTest");
        assertThat(content).contains("@Test");
        assertThat(content).contains("MockMvc");
    }

    @Test
    void generateServiceTest_shouldCreateValidTestFile() throws Exception {
        Path outputDir = tempDir.resolve("output");
        Files.createDirectories(outputDir);

        TestGeneratorCLI cli = new TestGeneratorCLI();
        cli.templateType = "service";
        cli.className = "UserService";
        cli.packageName = "com.example.service";
        cli.dtoClass = "UserDto";
        cli.entityClass = "User";
        cli.repositoryClass = "UserRepository";
        cli.idType = "Long";
        cli.idField = "id";
        cli.fields = "name, email";
        cli.outputRoot = outputDir;

        int result = cli.call();

        assertThat(result).isEqualTo(0);
        Path generatedFile = outputDir.resolve("src/test/java/com/example/service/UserServiceTest.java");
        assertThat(generatedFile).exists();
        String content = Files.readString(generatedFile);
        assertThat(content).contains("UserServiceTest");
        assertThat(content).contains("@Test");
        assertThat(content).contains("Mockito");
    }

    @Test
    void generateRepositoryTest_shouldCreateValidTestFile() throws Exception {
        Path outputDir = tempDir.resolve("output");
        Files.createDirectories(outputDir);

        TestGeneratorCLI cli = new TestGeneratorCLI();
        cli.templateType = "repository";
        cli.className = "UserRepository";
        cli.packageName = "com.example.repository";
        cli.entityClass = "User";
        cli.idType = "Long";
        cli.idField = "id";
        cli.fields = "name, email";
        cli.customMethods = "";
        cli.outputRoot = outputDir;

        int result = cli.call();

        assertThat(result).isEqualTo(0);
        Path generatedFile = outputDir.resolve("src/test/java/com/example/repository/UserRepositoryTest.java");
        assertThat(generatedFile).exists();
        String content = Files.readString(generatedFile);
        assertThat(content).contains("UserRepositoryTest");
        assertThat(content).contains("@DataJpaTest");
    }

    @Test
    void generateVaadinViewTest_shouldCreateValidTestFile() throws Exception {
        Path outputDir = tempDir.resolve("output");
        Files.createDirectories(outputDir);

        TestGeneratorCLI cli = new TestGeneratorCLI();
        cli.templateType = "vaadin-view";
        cli.className = "UserView";
        cli.packageName = "com.example.ui.view";
        cli.routePath = "users";
        cli.presenterClass = "UserPresenter";
        cli.binderFields = "name, email";
        cli.gridColumns = "name, email";
        cli.outputRoot = outputDir;

        int result = cli.call();

        assertThat(result).isEqualTo(0);
        Path generatedFile = outputDir.resolve("src/test/java/com/example/ui/view/UserViewTest.java");
        assertThat(generatedFile).exists();
        String content = Files.readString(generatedFile);
        assertThat(content).contains("UserViewTest");
        assertThat(content).contains("@Test");
    }

    @Test
    void generateDtoTest_shouldCreateValidTestFile() throws Exception {
        Path outputDir = tempDir.resolve("output");
        Files.createDirectories(outputDir);

        TestGeneratorCLI cli = new TestGeneratorCLI();
        cli.templateType = "dto";
        cli.className = "UserDto";
        cli.packageName = "com.example.dto";
        cli.fields = "private String name; private Long id;";
        cli.constructors = "public UserDto() {}";
        cli.gettersSetters = "public String getName() { return name; }";
        cli.outputRoot = outputDir;

        int result = cli.call();

        assertThat(result).isEqualTo(0);
        Path generatedFile = outputDir.resolve("src/test/java/com/example/dto/UserDtoTest.java");
        assertThat(generatedFile).exists();
        String content = Files.readString(generatedFile);
        assertThat(content).contains("UserDtoTest");
        assertThat(content).contains("@Test");
    }

    @Test
    void generateEntityTest_shouldCreateValidTestFile() throws Exception {
        Path outputDir = tempDir.resolve("output");
        Files.createDirectories(outputDir);

        TestGeneratorCLI cli = new TestGeneratorCLI();
        cli.templateType = "entity";
        cli.className = "User";
        cli.packageName = "com.example.entity";
        cli.tableName = "users";
        cli.idType = "Long";
        cli.idField = "id";
        cli.fields = "@Column private String name;";
        cli.relationships = "";
        cli.outputRoot = outputDir;

        int result = cli.call();

        assertThat(result).isEqualTo(0);
        Path generatedFile = outputDir.resolve("src/test/java/com/example/entity/UserTest.java");
        assertThat(generatedFile).exists();
        String content = Files.readString(generatedFile);
        assertThat(content).contains("UserTest");
        assertThat(content).contains("@DataJpaTest");
    }

    @Test
    void generateTest_unknownType_shouldReturnError() throws Exception {
        TestGeneratorCLI cli = new TestGeneratorCLI();
        cli.templateType = "invalid";
        cli.className = "Test";
        cli.packageName = "com.example";

        int result = cli.call();

        assertThat(result).isNotEqualTo(0);
    }

    @Test
    void generateTest_missingRequiredParams_shouldReturnError() throws Exception {
        TestGeneratorCLI cli = new TestGeneratorCLI();
        cli.templateType = "controller";
        cli.className = "TestController";
        cli.packageName = "com.example";

        int result = cli.call();

        assertThat(result).isNotEqualTo(0);
    }
}
