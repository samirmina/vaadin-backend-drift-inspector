package com.backendmcp.generator;

import com.backendmcp.vaadin.BinderBinding;
import com.backendmcp.vaadin.BinderUsage;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Generates JPA entity classes and Spring Data repository interfaces from
 * Vaadin binder configurations. Helps close Gap 2 (missing JPA entities,
 * repositories, and DTOs).
 */
public final class EntityGenerator {

    private static final Logger log = LoggerFactory.getLogger(EntityGenerator.class);

    private EntityGenerator() {}

    /**
     * Result of entity generation.
     */
    public static class GenerationResult {
        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
        public final String schemaVersion;
        public final boolean success;
        public final List<String> generatedFiles;
        public final List<String> errors;

        public GenerationResult(boolean success, List<String> generatedFiles, List<String> errors) {
            this("2.0", success, generatedFiles, errors);
        }

        public GenerationResult(String schemaVersion, boolean success, List<String> generatedFiles, List<String> errors) {
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
            this.success = success;
            this.generatedFiles = generatedFiles == null ? List.of() : generatedFiles;
            this.errors = errors == null ? List.of() : errors;
        }

        public String schemaVersion() { return schemaVersion; }
        public String toSummary() { return "GenerationResult[schemaVersion=" + schemaVersion + ", success=" + success + ", generated=" + generatedFiles.size() + ", errors=" + errors.size() + "]"; }
    }

    /**
     * Generates JPA entities and repositories from Vaadin binder bean types.
     *
     * @param vaadinRoot path to Vaadin source root
     * @param outputDir  directory to write generated entity and repository files
     * @return generation result with list of created files
     */
    public static GenerationResult generate(Path vaadinRoot, Path outputDir) {
        List<String> generatedFiles = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        try {
            VaadinAnalyzer vaadinAnalyzer = new VaadinAnalyzer();
            VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinRoot);

            // Collect unique bean types from binders
            Set<String> beanTypes = new LinkedHashSet<>();
            for (BinderUsage binder : vaadinModel.binders()) {
                if (binder.beanType() != null && !binder.beanType().isEmpty()) {
                    beanTypes.add(binder.beanType());
                }
            }

            if (beanTypes.isEmpty()) {
                return new GenerationResult(true, generatedFiles,
                    List.of("No Vaadin binders with bean types found"));
            }

            // Ensure output directory exists
            if (outputDir != null && !Files.exists(outputDir)) {
                Files.createDirectories(outputDir);
            }

            Path entityDir = outputDir != null
                    ? outputDir.resolve("entity")
                    : Path.of("entity");
            Path repoDir = outputDir != null
                    ? outputDir.resolve("repository")
                    : Path.of("repository");

            if (outputDir != null) {
                Files.createDirectories(entityDir);
                Files.createDirectories(repoDir);
            }

            for (String beanType : beanTypes) {
                try {
                    String simpleClassName = simpleName(beanType);
                    List<BinderBinding> allBindings = collectBindings(vaadinModel, beanType);

                    // Generate entity
                    String entitySource = generateEntitySource(simpleClassName, allBindings);
                    Path entityFile = entityDir.resolve(simpleClassName + ".java");
                    if (outputDir != null) {
                        Files.writeString(entityFile, entitySource);
                    } else {
                        log.info("Generated entity source:\n{}", entitySource);
                    }
                    generatedFiles.add(entityFile.toString());

                    // Generate repository
                    String repoSource = generateRepositorySource(simpleClassName);
                    Path repoFile = repoDir.resolve(simpleClassName + "Repository.java");
                    if (outputDir != null) {
                        Files.writeString(repoFile, repoSource);
                    } else {
                        log.info("Generated repository source:\n{}", repoSource);
                    }
                    generatedFiles.add(repoFile.toString());

                } catch (Exception e) {
                    errors.add("Failed to generate entity for " + beanType + ": " + e.getMessage());
                }
            }

        } catch (Exception e) {
            errors.add("Generation failed: " + e.getMessage());
        }

        boolean success = errors.isEmpty();
        return new GenerationResult(success, generatedFiles, errors);
    }

    private static List<BinderBinding> collectBindings(VaadinModel model, String beanType) {
        List<BinderBinding> bindings = new ArrayList<>();
        for (BinderUsage binder : model.binders()) {
            if (beanType.equals(binder.beanType())) {
                bindings.addAll(binder.bindings());
            }
        }
        return bindings;
    }

    private static String generateEntitySource(String className, List<BinderBinding> bindings) {
        // Determine fields: use bindings if available, otherwise default id field
        List<String> fieldNames = new ArrayList<>();
        for (BinderBinding b : bindings) {
            String fn = b.fieldName() != null && !b.fieldName().isEmpty()
                    ? b.fieldName()
                    : b.propertyPath();
            if (fn != null && !fn.isEmpty() && !fieldNames.contains(fn)) {
                fieldNames.add(fn);
            }
        }
        if (fieldNames.isEmpty()) {
            fieldNames.add("name");
        }

        StringBuilder fields = new StringBuilder();
        for (String fn : fieldNames) {
            String camel = toCamelCase(fn);
            String column = columnName(fn);
            fields.append("    @Column(name = \"%s\")\n".formatted(column));
            fields.append("    private String %s;\n\n".formatted(camel));
        }

        String idField = "id";
        return """
                package com.backendmcp.model.entity;

                import jakarta.persistence.Column;
                import jakarta.persistence.Entity;
                import jakarta.persistence.GeneratedValue;
                import jakarta.persistence.GenerationType;
                import jakarta.persistence.Id;
                import jakarta.persistence.Table;
                import java.util.Objects;
                import java.util.UUID;

                /**
                 * Auto-generated JPA entity for Vaadin binder bean type: %s
                 * <p>
                 * Generated by backend-mcp generate_entity tool.
                 * Review and customize before production use.
                 */
                @Entity
                @Table(name = "%s")
                public class %s {

                    @Id
                    @GeneratedValue(strategy = GenerationType.UUID)
                    @Column(name = "id", updatable = false, nullable = false)
                    private UUID id;

                    %s

                    public %s() {}

                    public UUID getId() { return id; }
                    public void setId(UUID id) { this.id = id; }
                    %s
                    @Override
                    public boolean equals(Object o) {
                        if (this == o) return true;
                        if (!(o instanceof %s)) return false;
                        %s that = (%s) o;
                        return Objects.equals(id, that.id);
                    }

                    @Override
                    public int hashCode() {
                        return Objects.hash(id);
                    }
                }
                """.formatted(
                className,
                tableName(className),
                className,
                fields,
                className,
                gettersSetters(className, fieldNames),
                className,
                className,
                className
        );
    }

    private static String gettersSetters(String className, List<String> fieldNames) {
        StringBuilder sb = new StringBuilder();
        for (String fn : fieldNames) {
            String camel = toCamelCase(fn);
            String capitalized = Character.toUpperCase(camel.charAt(0)) + camel.substring(1);
            sb.append("    public String get%s() { return %s; }\n".formatted(capitalized, camel));
            sb.append("    public void set%s(String %s) { this.%s = %s; }\n\n".formatted(capitalized, camel, camel, camel, camel));
        }
        return sb.toString();
    }

    private static String generateRepositorySource(String className) {
        return """
                package com.backendmcp.model.repository;

                import com.backendmcp.model.entity.%s;
                import org.springframework.data.jpa.repository.JpaRepository;
                import org.springframework.stereotype.Repository;
                import java.util.UUID;

                /**
                 * Auto-generated Spring Data repository for entity: %s
                 * <p>
                 * Generated by backend-mcp generate_entity tool.
                 * Review and customize before production use.
                 */
                @Repository
                public interface %sRepository extends JpaRepository<%s, UUID> {
                }
                """.formatted(className, className, className, className);
    }

    private static String simpleName(String fqn) {
        int lastDot = fqn.lastIndexOf('.');
        return lastDot >= 0 ? fqn.substring(lastDot + 1) : fqn;
    }

    private static String tableName(String className) {
        // Convert CamelCase to snake_case: UserProfile -> user_profile
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < className.length(); i++) {
            char c = className.charAt(i);
            if (Character.isUpperCase(c) && i > 0) {
                sb.append('_');
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }

    private static String columnName(String fieldName) {
        return tableName(fieldName);
    }

    private static String toCamelCase(String input) {
        if (input == null || input.isEmpty()) return input;
        String[] parts = input.split("[^a-zA-Z0-9]+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) continue;
            if (i == 0) {
                sb.append(Character.toLowerCase(part.charAt(0)));
                if (part.length() > 1) sb.append(part.substring(1));
            } else {
                sb.append(Character.toUpperCase(part.charAt(0)));
                if (part.length() > 1) sb.append(part.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.toString();
    }
}
