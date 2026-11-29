package com.backendmcp.testgen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Engine for generating tests from templates.
 * Supports Controller, Service, Repository, Vaadin View, DTO, and Entity test generation.
 */
public class TestTemplateEngine {

    private static final Logger log = LoggerFactory.getLogger(TestTemplateEngine.class);

    private final Map<String, Template> templates = new HashMap<>();
    private final Path templateDir;

    public TestTemplateEngine() {
        this(Paths.get("src/main/java/com/backendmcp/testgen/templates"));
    }

    public TestTemplateEngine(Path templateDir) {
        this.templateDir = templateDir;
        loadBuiltinTemplates();
        loadExternalTemplates();
    }

    private void loadBuiltinTemplates() {
        // Controller Test Template
        templates.put("controller", new Template(
            "Spring REST Controller Test",
            "controller",
            CONTROLLER_TEST_TEMPLATE,
            Map.of(
                "packageName", "Java package name (e.g., com.example.controller)",
                "className", "Controller class name (e.g., UserController)",
                "basePath", "Controller base path (e.g., /api/users)",
                "dtoClass", "DTO class name (e.g., UserDto)",
                "entityClass", "Entity class name (e.g., User)",
                "serviceClass", "Service class name (e.g., UserService)",
                "idType", "ID field type (e.g., Long, UUID)",
                "idField", "ID field name (e.g., id)",
                "fields", "Comma-separated field names for test data"
            ),
            "src/test/java/{packagePath}/{className}Test.java"
        ));

        // Service Test Template
        templates.put("service", new Template(
            "Spring Service Test",
            "service",
            SERVICE_TEST_TEMPLATE,
            Map.of(
                "packageName", "Java package name (e.g., com.example.service)",
                "className", "Service class name (e.g., UserService)",
                "entityClass", "Entity class name (e.g., User)",
                "repositoryClass", "Repository class name (e.g., UserRepository)",
                "dtoClass", "DTO class name (e.g., UserDto)",
                "idType", "ID field type (e.g., Long, UUID)",
                "idField", "ID field name (e.g., id)",
                "fields", "Comma-separated field names for test data"
            ),
            "src/test/java/{packagePath}/{className}Test.java"
        ));

        // Repository Test Template
        templates.put("repository", new Template(
            "Spring Data JPA Repository Test",
            "repository",
            REPOSITORY_TEST_TEMPLATE,
            Map.of(
                "packageName", "Java package name (e.g., com.example.repository)",
                "className", "Repository class name (e.g., UserRepository)",
                "entityClass", "Entity class name (e.g., User)",
                "idType", "ID field type (e.g., Long, UUID)",
                "idField", "ID field name (e.g., id)",
                "fields", "Comma-separated field names for test data",
                "customMethods", "Custom query method signatures (one per line)"
            ),
            "src/test/java/{packagePath}/{className}Test.java"
        ));

        // Vaadin View Test Template
        templates.put("vaadin-view", new Template(
            "Vaadin View Test",
            "vaadin-view",
            VAADIN_VIEW_TEST_TEMPLATE,
            Map.of(
                "packageName", "Java package name (e.g., com.example.ui.view)",
                "className", "View class name (e.g., UserView)",
                "routePath", "View route path (e.g., users)",
                "presenterClass", "Presenter/ViewModel class name (e.g., UserPresenter)",
                "binderFields", "Comma-separated binder field names",
                "gridColumns", "Comma-separated grid column names"
            ),
            "src/test/java/{packagePath}/{className}Test.java"
        ));

        // DTO Test Template
        templates.put("dto", new Template(
            "DTO Test",
            "dto",
            DTO_TEST_TEMPLATE,
            Map.of(
                "packageName", "Java package name (e.g., com.example.dto)",
                "className", "DTO class name (e.g., UserDto)",
                "fields", "Comma-separated field declarations (e.g., private String name; private Long id;)",
                "constructors", "Constructor declarations",
                "gettersSetters", "Getter/setter method declarations"
            ),
            "src/test/java/{packagePath}/{className}Test.java"
        ));

        // Entity Test Template
        templates.put("entity", new Template(
            "JPA Entity Test",
            "entity",
            ENTITY_TEST_TEMPLATE,
            Map.of(
                "packageName", "Java package name (e.g., com.example.entity)",
                "className", "Entity class name (e.g., User)",
                "tableName", "Database table name (e.g., users)",
                "idType", "ID field type (e.g., Long, UUID)",
                "idField", "ID field name (e.g., id)",
                "fields", "Comma-separated field declarations with JPA annotations",
                "relationships", "Relationship field declarations (e.g., @OneToMany List<Order> orders)"
            ),
            "src/test/java/{packagePath}/{className}Test.java"
        ));
    }

    private void loadExternalTemplates() {
        if (!Files.exists(templateDir)) {
            return;
        }
        try {
            Files.walk(templateDir)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".template"))
                .forEach(p -> {
                    try {
                        String content = Files.readString(p);
                        String name = p.getFileName().toString().replace(".template", "");
                        // Parse front matter if present
                        Template template = parseTemplateFile(name, content);
                        templates.put(name, template);
                    } catch (IOException e) {
                        log.warn("Failed to load template: {}", p);
                    }
                });
        } catch (IOException ignored) {
        }
    }

    private Template parseTemplateFile(String name, String content) {
        // Simple format: first lines as YAML front matter, then template
        // For now, use builtin defaults
        return templates.getOrDefault(name, new Template(name, name, content, Map.of(), ""));
    }

    public Template getTemplate(String type) {
        return templates.get(type);
    }

    public List<String> listTemplates() {
        return new ArrayList<>(templates.keySet());
    }

    public Path generateTest(String templateType, Map<String, String> values, Path outputRoot) throws IOException {
        Template template = templates.get(templateType);
        if (template == null) {
            throw new IllegalArgumentException("Unknown template type: " + templateType + 
                ". Available: " + String.join(", ", templates.keySet()));
        }

        // Validate required placeholders
        for (String placeholder : template.placeholders().keySet()) {
            if (!values.containsKey(placeholder)) {
                throw new IllegalArgumentException("Missing required placeholder: " + placeholder + 
                    " (" + template.placeholders().get(placeholder) + ")");
            }
        }

        // Add computed values
        Map<String, String> allValues = new HashMap<>(values);
        if (!allValues.containsKey("packagePath")) {
            allValues.put("packagePath", allValues.get("packageName").replace(".", "/"));
        }
        if (!allValues.containsKey("className")) {
            allValues.put("className", allValues.get("className"));
        }
        
        // Add testId based on idType
        String idType = allValues.getOrDefault("idType", "Long");
        String testId = getTestIdValue(idType);
        allValues.put("testId", testId);

        String rendered = template.render(allValues);
        String outputPath = template.generateOutputPath(allValues);
        
        Path fullOutputPath = outputRoot.resolve(outputPath);
        Files.createDirectories(fullOutputPath.getParent());
        Files.writeString(fullOutputPath, rendered);
        
        return fullOutputPath;
    }
    
    private String getTestIdValue(String idType) {
        return switch (idType.toLowerCase()) {
            case "long" -> "1L";
            case "uuid" -> "java.util.UUID.randomUUID()";
            case "string" -> "\"test-id\"";
            case "integer", "int" -> "1";
            default -> "1L";
        };
    }

    // ==================== BUILTIN TEMPLATES ====================

    private static final String CONTROLLER_TEST_TEMPLATE = """
        package {{packageName}};

        import {{packageName}}.{{dtoClass}};
        import {{packageName}}.{{entityClass}};
        import {{packageName}}.{{serviceClass}};
        import org.junit.jupiter.api.Test;
        import org.junit.jupiter.api.extension.ExtendWith;
        import org.mockito.InjectMocks;
        import org.mockito.Mock;
        import org.mockito.junit.jupiter.MockitoExtension;
        import org.springframework.http.MediaType;
        import org.springframework.test.web.servlet.MockMvc;
        import org.springframework.test.web.servlet.setup.MockMvcBuilders;

        import java.util.List;

        import static org.mockito.ArgumentMatchers.any;
        import static org.mockito.ArgumentMatchers.eq;
        import static org.mockito.Mockito.*;
        import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
        import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

        /**
         * Test for {{className}}.
         * Generated by TestTemplateEngine - customize as needed.
         */
        @ExtendWith(MockitoExtension.class)
        class {{className}}Test {

            private MockMvc mockMvc;

            @Mock
            private {{serviceClass}} {{serviceClass?uncap_first}};

            @InjectMocks
            private {{className}} {{className?uncap_first}};

            void setUp() {
                mockMvc = MockMvcBuilders.standaloneSetup({{className?uncap_first}}).build();
            }

            @Test
            void getAll_returnsList() throws Exception {
                // Given
                {{entityClass}} entity = createTestEntity();
                {{dtoClass}} dto = createTestDto();
                when({{serviceClass?uncap_first}}.findAll()).thenReturn(List.of(dto));

                // When/Then
                mockMvc.perform(get("{{basePath}}")
                        .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].{{idField}}").value(entity.get{{idField?cap_first}}()));

                verify({{serviceClass?uncap_first}}).findAll();
            }

            @Test
            void getById_whenExists_returnsDto() throws Exception {
                // Given
                {{idType}} id = {{testId}};
                {{dtoClass}} dto = createTestDto();
                when({{serviceClass?uncap_first}}.findById(id)).thenReturn(java.util.Optional.of(dto));

                // When/Then
                mockMvc.perform(get("{{basePath}}/{id}", id)
                        .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.{{idField}}").value(id));

                verify({{serviceClass?uncap_first}}).findById(id);
            }

            @Test
            void getById_whenNotExists_returns404() throws Exception {
                // Given
                {{idType}} id = {{testId}};
                when({{serviceClass?uncap_first}}.findById(id)).thenReturn(java.util.Optional.empty());

                // When/Then
                mockMvc.perform(get("{{basePath}}/{id}", id)
                        .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isNotFound());

                verify({{serviceClass?uncap_first}}).findById(id);
            }

            @Test
            void create_returnsCreated() throws Exception {
                // Given
                {{dtoClass}} requestDto = createTestDto();
                {{dtoClass}} responseDto = createTestDto();
                when({{serviceClass?uncap_first}}.create(any())).thenReturn(responseDto);

                // When/Then
                mockMvc.perform(post("{{basePath}}")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(asJsonString(requestDto)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.{{idField}}").exists());

                verify({{serviceClass?uncap_first}}).create(any());
            }

            @Test
            void update_whenExists_returnsUpdated() throws Exception {
                // Given
                {{idType}} id = {{testId}};
                {{dtoClass}} requestDto = createTestDto();
                {{dtoClass}} responseDto = createTestDto();
                when({{serviceClass?uncap_first}}.update(eq(id), any())).thenReturn(responseDto);

                // When/Then
                mockMvc.perform(put("{{basePath}}/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(asJsonString(requestDto)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.{{idField}}").exists());

                verify({{serviceClass?uncap_first}}).update(eq(id), any());
            }

            @Test
            void delete_whenExists_returnsNoContent() throws Exception {
                // Given
                {{idType}} id = {{testId}};
                doNothing().when({{serviceClass?uncap_first}}).delete(id);

                // When/Then
                mockMvc.perform(delete("{{basePath}}/{id}", id))
                    .andExpect(status().isNoContent());

                verify({{serviceClass?uncap_first}}).delete(id);
            }

            private {{entityClass}} createTestEntity() {
                {{entityClass}} entity = new {{entityClass}}();
                // Fields: {{fields}} (set by generated context)
                return entity;
            }

            private {{dtoClass}} createTestDto() {
                {{dtoClass}} dto = new {{dtoClass}}();
                // Fields: {{fields}} (set by generated context)
                return dto;
            }

            private String asJsonString(Object obj) {
                try {
                    return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(obj);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
        }
        """;

    private static final String SERVICE_TEST_TEMPLATE = """
        package {{packageName}};

        import {{packageName}}.{{entityClass}};
        import {{packageName}}.{{repositoryClass}};
        import {{packageName}}.{{dtoClass}};
        import org.junit.jupiter.api.Test;
        import org.junit.jupiter.api.extension.ExtendWith;
        import org.mockito.InjectMocks;
        import org.mockito.Mock;
        import org.mockito.junit.jupiter.MockitoExtension;

        import java.util.List;
        import java.util.Optional;

        import static org.assertj.core.api.Assertions.*;
        import static org.mockito.ArgumentMatchers.any;
        import static org.mockito.Mockito.*;

        /**
         * Test for {{className}}.
         * Generated by TestTemplateEngine - customize as needed.
         */
        @ExtendWith(MockitoExtension.class)
        class {{className}}Test {

            @Mock
            private {{repositoryClass}} {{repositoryClass?uncap_first}};

            @InjectMocks
            private {{className}} {{className?uncap_first}};

            @Test
            void findAll_returnsAllDtos() {
                // Given
                {{entityClass}} entity = createTestEntity();
                when({{repositoryClass?uncap_first}}.findAll()).thenReturn(List.of(entity));

                // When
                List<{{dtoClass}}> result = {{className?uncap_first}}.findAll();

                // Then
                assertThat(result).hasSize(1);
                verify({{repositoryClass?uncap_first}}).findAll();
            }

            @Test
            void findById_whenExists_returnsDto() {
                // Given
                {{idType}} id = {{testId}};
                {{entityClass}} entity = createTestEntity();
                when({{repositoryClass?uncap_first}}.findById(id)).thenReturn(Optional.of(entity));

                // When
                Optional<{{dtoClass}}> result = {{className?uncap_first}}.findById(id);

                // Then
                assertThat(result).isPresent();
                verify({{repositoryClass?uncap_first}}).findById(id);
            }

            @Test
            void findById_whenNotExists_returnsEmpty() {
                // Given
                {{idType}} id = {{testId}};
                when({{repositoryClass?uncap_first}}.findById(id)).thenReturn(Optional.empty());

                // When
                Optional<{{dtoClass}}> result = {{className?uncap_first}}.findById(id);

                // Then
                assertThat(result).isEmpty();
                verify({{repositoryClass?uncap_first}}).findById(id);
            }

            @Test
            void create_savesAndReturnsDto() {
                // Given
                {{dtoClass}} dto = createTestDto();
                {{entityClass}} savedEntity = createTestEntity();
                when({{repositoryClass?uncap_first}}.save(any())).thenReturn(savedEntity);

                // When
                {{dtoClass}} result = {{className?uncap_first}}.create(dto);

                // Then
                assertThat(result).isNotNull();
                verify({{repositoryClass?uncap_first}}).save(any());
            }

            @Test
            void update_whenExists_updatesAndReturnsDto() {
                // Given
                {{idType}} id = {{testId}};
                {{dtoClass}} dto = createTestDto();
                {{entityClass}} existingEntity = createTestEntity();
                {{entityClass}} updatedEntity = createTestEntity();
                when({{repositoryClass?uncap_first}}.findById(id)).thenReturn(Optional.of(existingEntity));
                when({{repositoryClass?uncap_first}}.save(any())).thenReturn(updatedEntity);

                // When
                {{dtoClass}} result = {{className?uncap_first}}.update(id, dto);

                // Then
                assertThat(result).isNotNull();
                verify({{repositoryClass?uncap_first}}).findById(id);
                verify({{repositoryClass?uncap_first}}).save(any());
            }

            @Test
            void update_whenNotExists_throwsException() {
                // Given
                {{idType}} id = {{testId}};
                {{dtoClass}} dto = createTestDto();
                when({{repositoryClass?uncap_first}}.findById(id)).thenReturn(Optional.empty());

                // When/Then
                assertThatThrownBy(() -> {{className?uncap_first}}.update(id, dto))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("not found");

                verify({{repositoryClass?uncap_first}}).findById(id);
                verify({{repositoryClass?uncap_first}}, never()).save(any());
            }

            @Test
            void delete_whenExists_deletesEntity() {
                // Given
                {{idType}} id = {{testId}};
                {{entityClass}} entity = createTestEntity();
                when({{repositoryClass?uncap_first}}.findById(id)).thenReturn(Optional.of(entity));
                doNothing().when({{repositoryClass?uncap_first}}).deleteById(id);

                // When
                {{className?uncap_first}}.delete(id);

                // Then
                verify({{repositoryClass?uncap_first}}).findById(id);
                verify({{repositoryClass?uncap_first}}).deleteById(id);
            }

            private {{entityClass}} createTestEntity() {
                {{entityClass}} entity = new {{entityClass}}();
                // Fields: {{fields}} (set by generated context)
                return entity;
            }

            private {{dtoClass}} createTestDto() {
                {{dtoClass}} dto = new {{dtoClass}}();
                // Fields: {{fields}} (set by generated context)
                return dto;
            }
        }
        """;

    private static final String REPOSITORY_TEST_TEMPLATE = """
        package {{packageName}};

        import {{packageName}}.{{entityClass}};
        import org.junit.jupiter.api.Test;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
        import org.springframework.test.context.jdbc.Sql;

        import java.util.List;
        import java.util.Optional;

        import static org.assertj.core.api.Assertions.*;

        /**
         * Test for {{className}}.
         * Generated by TestTemplateEngine - customize as needed.
         */
        @DataJpaTest
        @Sql(scripts = "/test-data.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
        class {{className}}Test {

            @Autowired
            private {{className}} {{className?uncap_first}};

            @Test
            void findById_whenExists_returnsEntity() {
                // Given
                {{idType}} id = {{testId}};

                // When
                Optional<{{entityClass}}> result = {{className?uncap_first}}.findById(id);

                // Then
                assertThat(result).isPresent();
                assertThat(result.get().get{{idField?cap_first}}()).isEqualTo(id);
            }

            @Test
            void findById_whenNotExists_returnsEmpty() {
                // Given
                {{idType}} id = 999L;

                // When
                Optional<{{entityClass}}> result = {{className?uncap_first}}.findById(id);

                // Then
                assertThat(result).isEmpty();
            }

            @Test
            void findAll_returnsAllEntities() {
                // When
                List<{{entityClass}}> result = {{className?uncap_first}}.findAll();

                // Then
                assertThat(result).isNotEmpty();
            }

            @Test
            void save_persistsEntity() {
                // Given
                {{entityClass}} entity = createTestEntity();

                // When
                {{entityClass}} saved = {{className?uncap_first}}.save(entity);

                // Then
                assertThat(saved).isNotNull();
                assertThat(saved.get{{idField?cap_first}}()).isNotNull();
            }

            @Test
            void delete_removesEntity() {
                // Given
                {{entityClass}} entity = createTestEntity();
                {{entityClass}} saved = {{className?uncap_first}}.save(entity);
                {{idType}} id = saved.get{{idField?cap_first}}();

                // When
                {{className?uncap_first}}.deleteById(id);

                // Then
                assertThat({{className?uncap_first}}.findById(id)).isEmpty();
            }

            {{customMethods}}

            private {{entityClass}} createTestEntity() {
                {{entityClass}} entity = new {{entityClass}}();
                // Fields: {{fields}} (set by generated context)
                return entity;
            }
        }
        """;

    private static final String VAADIN_VIEW_TEST_TEMPLATE = """
        package {{packageName}};

        import com.vaadin.flow.component.Component;
        import com.vaadin.flow.component.grid.Grid;
        import com.vaadin.flow.data.binder.Binder;
        import org.junit.jupiter.api.Test;
        import org.junit.jupiter.api.extension.ExtendWith;
        import org.mockito.Mock;
        import org.mockito.junit.jupiter.MockitoExtension;

        import static org.assertj.core.api.Assertions.*;
        import static org.mockito.Mockito.*;

        /**
         * Test for {{className}}.
         * Generated by TestTemplateEngine - customize as needed.
         */
        @ExtendWith(MockitoExtension.class)
        class {{className}}Test {

            @Mock
            private {{presenterClass}} presenter;

            @Test
            void constructor_initializesComponents() {
                // When
                {{className}} view = new {{className}}(presenter);

                // Then
                assertThat(view).isNotNull();
                assertThat(view.getRoutePath()).isEqualTo("{{routePath}}");
            }

            @Test
            void binder_bindsFieldsCorrectly() {
                // Given
                {{className}} view = new {{className}}(presenter);
                Binder<?> binder = view.getBinder();

                // Then
                assertThat(binder).isNotNull();
                // Binder fields: {{binderFields}}
            }

            @Test
            void grid_hasCorrectColumns() {
                // Given
                {{className}} view = new {{className}}(presenter);
                Grid<?> grid = view.getGrid();

                // Then
                assertThat(grid).isNotNull();
                // Grid columns: {{gridColumns}}
            }

            @Test
            void refresh_updatesGridData() {
                // Given
                {{className}} view = new {{className}}(presenter);
                when(presenter.getAll()).thenReturn(List.of());

                // When
                view.refresh();

                // Then
                verify(presenter).getAll();
            }

            @Test
            void save_delegatesToPresenter() {
                // Given
                {{className}} view = new {{className}}(presenter);
                Object formData = new Object();

                // When
                view.save(formData);

                // Then
                verify(presenter).save(formData);
            }

            @Test
            void delete_delegatesToPresenter() {
                // Given
                {{className}} view = new {{className}}(presenter);
                Long id = 1L;

                // When
                view.delete(id);

                // Then
                verify(presenter).delete(id);
            }
        }
        """;

    private static final String DTO_TEST_TEMPLATE = """
        package {{packageName}};

        import org.junit.jupiter.api.Test;
        import org.junit.jupiter.params.ParameterizedTest;
        import org.junit.jupiter.params.provider.ValueSource;

        import static org.assertj.core.api.Assertions.*;

        /**
         * Test for {{className}}.
         * Generated by TestTemplateEngine - customize as needed.
         */
        class {{className}}Test {

            @Test
            void constructor_createsInstance() {
                // When
                {{className}} dto = new {{className}}();

                // Then
                assertThat(dto).isNotNull();
            }

            @Test
            void gettersAndSetters_workCorrectly() {
                // Given
                {{className}} dto = new {{className}}();
                // Fields: {{fields}}

                // When/Then - test each field
                // dto.setField(value);
                // assertThat(dto.getField()).isEqualTo(value);
            }

            @Test
            void equalsAndHashCode_consistent() {
                // Given
                {{className}} dto1 = createTestDto();
                {{className}} dto2 = createTestDto();

                // When/Then
                assertThat(dto1).isEqualTo(dto2);
                assertThat(dto1.hashCode()).isEqualTo(dto2.hashCode());
            }

            @Test
            void toString_containsClassName() {
                // Given
                {{className}} dto = createTestDto();

                // When
                String result = dto.toString();

                // Then
                assertThat(result).contains("{{className}}");
            }

            private {{className}} createTestDto() {
                {{className}} dto = new {{className}}();
                // Fields: {{fields}} (set by generated context)
                return dto;
            }
        }
        """;

    private static final String ENTITY_TEST_TEMPLATE = """
        package {{packageName}};

        import org.junit.jupiter.api.Test;
        import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
        import org.springframework.test.context.jdbc.Sql;

        import jakarta.persistence.EntityManager;
        import jakarta.persistence.PersistenceContext;

        import static org.assertj.core.api.Assertions.*;

        /**
         * Test for {{className}} entity.
         * Generated by TestTemplateEngine - customize as needed.
         */
        @DataJpaTest
        @Sql(scripts = "/test-data.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
        class {{className}}Test {

            @PersistenceContext
            private EntityManager entityManager;

            @Test
            void persist_savesEntityWithGeneratedId() {
                // Given
                {{className}} entity = createTestEntity();

                // When
                entityManager.persist(entity);
                entityManager.flush();

                // Then
                assertThat(entity.get{{idField?cap_first}}()).isNotNull();
            }

            @Test
            void findById_retrievesEntity() {
                // Given
                {{className}} entity = createTestEntity();
                entityManager.persist(entity);
                entityManager.flush();
                {{idType}} id = entity.get{{idField?cap_first}}();

                // When
                {{className}} found = entityManager.find({{className}}.class, id);

                // Then
                assertThat(found).isNotNull();
                assertThat(found.get{{idField?cap_first}}()).isEqualTo(id);
            }

            @Test
            void update_modifiesEntity() {
                // Given
                {{className}} entity = createTestEntity();
                entityManager.persist(entity);
                entityManager.flush();

                // When
                // Modify fields as needed for update scenario
                entityManager.merge(entity);
                entityManager.flush();

                // Then
                {{className}} found = entityManager.find({{className}}.class, entity.get{{idField?cap_first}}());
                assertThat(found).isNotNull();
                // Verify modified fields in response/assertions
            }

            @Test
            void delete_removesEntity() {
                // Given
                {{className}} entity = createTestEntity();
                entityManager.persist(entity);
                entityManager.flush();
                {{idType}} id = entity.get{{idField?cap_first}}();

                // When
                {{className}} toDelete = entityManager.find({{className}}.class, id);
                entityManager.remove(toDelete);
                entityManager.flush();

                // Then
                assertThat(entityManager.find({{className}}.class, id)).isNull();
            }

            @Test
            void relationships_workCorrectly() {
                // Relationships: {{relationships}}
            }

            private {{className}} createTestEntity() {
                {{className}} entity = new {{className}}();
                // Fields: {{fields}} (set by generated context)
                return entity;
            }
        }
        """;
}