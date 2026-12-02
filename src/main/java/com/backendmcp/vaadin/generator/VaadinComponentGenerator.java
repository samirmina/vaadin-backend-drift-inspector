package com.backendmcp.vaadin.generator;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.DtoDefinition;
import com.backendmcp.backend.EntityField;
import com.backendmcp.vaadin.BinderUsage;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Locale;

/**
 * Generates domain-specific Vaadin component classes from backend model
 * analysis.
 * <p>
 * Produces:
 * <ul>
 *   <li>{@code EntityGrid} — data grid backed by backend entities</li>
 *   <li>{@code EntityForm} — CRUD form with binder</li>
 *   <li>{@code EntityDetailView} — read-only detail view</li>
 *   <li>Binder configuration connecting Vaadin fields to backend DTOs</li>
 * </ul>
 */
public final class VaadinComponentGenerator {

    private VaadinComponentGenerator() {}

    public static class GenerationResult {
        @JsonProperty("schemaVersion")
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
            this.generatedFiles = generatedFiles == null ? List.of() : List.copyOf(generatedFiles);
            this.errors = errors == null ? List.of() : List.copyOf(errors);
        }

        public String schemaVersion() { return schemaVersion; }
        public boolean success() { return success; }
        public List<String> generatedFiles() { return generatedFiles; }
        public List<String> errors() { return errors; }

        public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("Schema Version: ").append(schemaVersion).append("\n");
            sb.append("Success: ").append(success).append("\n");
            sb.append("Generated files: ").append(generatedFiles.size()).append("\n");
            sb.append("Errors: ").append(errors.size()).append("\n");
            for (String e : errors) sb.append("  - ").append(e).append("\n");
            return sb.toString();
        }
    }

    public static GenerationResult generate(Path vaadinRoot, Path backendRoot, Path outputDir) {
        List<String> generatedFiles = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        try {
            BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendRoot);
            BackendModel backendModel = backendAnalyzer.analyze(backendRoot);

            VaadinAnalyzer vaadinAnalyzer = new VaadinAnalyzer();
            VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinRoot);

            if (outputDir != null && !Files.exists(outputDir)) {
                Files.createDirectories(outputDir);
            }
            Path componentDir = outputDir != null
                    ? outputDir.resolve("component")
                    : Path.of("component");
            if (outputDir != null) {
                Files.createDirectories(componentDir);
            }

            // Generate components for each DTO/entity
            for (DtoDefinition dto : backendModel.dtos()) {
                String simpleDtoName = simpleName(dto.className());
                String entityName = findEntityName(dto, backendModel);

                // EntityGrid
                String gridSource = generateEntityGrid(simpleDtoName, dto, entityName, backendModel);
                Path gridFile = componentDir.resolve(simpleDtoName + "Grid.java");
                writeFile(gridFile, gridSource, generatedFiles);

                // EntityForm
                String formSource = generateEntityForm(simpleDtoName, dto, entityName, backendModel);
                Path formFile = componentDir.resolve(simpleDtoName + "Form.java");
                writeFile(formFile, formSource, generatedFiles);

                // DetailView
                String detailSource = generateEntityDetailView(simpleDtoName, dto, entityName, backendModel);
                Path detailFile = componentDir.resolve(simpleDtoName + "DetailView.java");
                writeFile(detailFile, detailSource, generatedFiles);
            }

            // Also generate from Vaadin binder usages that may not have DTOs
            for (BinderUsage binder : vaadinModel.binders()) {
                String beanType = binder.beanType();
                if (beanType == null || beanType.isEmpty()) continue;
                String simpleBeanName = simpleName(beanType);
                boolean alreadyGenerated = backendModel.dtos().stream()
                        .anyMatch(dto -> simpleName(dto.className()).equals(simpleBeanName));
                if (alreadyGenerated) continue;

                String gridSource = generateEntityGrid(simpleBeanName, null, beanType, backendModel);
                Path gridFile = componentDir.resolve(simpleBeanName + "Grid.java");
                writeFile(gridFile, gridSource, generatedFiles);
            }

        } catch (Exception e) {
            errors.add("Component generation failed: " + e.getMessage());
        }

        boolean success = errors.isEmpty();
        return new GenerationResult(success, generatedFiles, errors);
    }

    private static void writeFile(Path file, String content, List<String> generatedFiles)
            throws IOException {
        if (content == null || content.isEmpty()) return;
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
        generatedFiles.add(file.toString());
    }

    private static String generateEntityGrid(String className, DtoDefinition dto, String entityName,
                                             BackendModel model) {
        List<String> fields = new ArrayList<>();
        if (dto != null) {
            for (var f : dto.fields()) {
                fields.add(f.fieldName());
            }
        } else {
            for (var ef : model.entityFields()) {
                if (ef.entityClass().equals(entityName)) {
                    fields.add(ef.fieldName());
                }
            }
        }
        if (fields.isEmpty()) {
            fields.add("name");
        }

        StringBuilder columns = new StringBuilder();
        for (String f : fields) {
            String camel = toCamelCase(f);
            String capitalized = Character.toUpperCase(camel.charAt(0)) + camel.substring(1);
            columns.append("        grid.addColumn(%s::get%s).setHeader(\"%s\");\n"
                    .formatted(entityName != null ? "item" : "item", capitalized, f));
        }

        return """
                package com.backendmcp.vaadin.component;

                import com.backendmcp.vaadin.theme.AppComponentStyles;
                import com.vaadin.flow.component.grid.Grid;
                import com.vaadin.flow.component.html.Div;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;

                /**
                 * Data grid for %s entities.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_components tool.
                 * Review and customize before production use.
                 */
                public class %sGrid extends VerticalLayout {

                    private final Grid<%s> grid;

                    public %sGrid() {
                        setWidthFull();
                        setPadding(false);
                        setSpacing(false);

                        grid = new Grid<>(%s.class);
                        grid.setWidthFull();
                        grid.setHeightFull();
                        grid.getStyle()
                            .set("border", "1px solid var(--app-outline-variant)")
                            .set("border-radius", "var(--app-radius-md)")
                            .set("overflow", "hidden");

                        %s

                        add(grid);
                        setFlexGrow(1, grid);
                        setHeightFull();
                    }

                    public void setItems(java.util.List<%s> items) {
                        grid.setItems(items);
                    }

                    public Grid<%s> getGrid() {
                        return grid;
                    }
                }
                """.formatted(className, className, entityName != null ? entityName : className,
                        className, entityName != null ? entityName : className,
                        columns, className, entityName != null ? entityName : className);
    }

    private static String generateEntityForm(String className, DtoDefinition dto, String entityName,
                                             BackendModel model) {
        List<String> fields = new ArrayList<>();
        if (dto != null) {
            for (var f : dto.fields()) {
                fields.add(f.fieldName());
            }
        } else {
            for (var ef : model.entityFields()) {
                if (ef.entityClass().equals(entityName)) {
                    fields.add(ef.fieldName());
                }
            }
        }
        if (fields.isEmpty()) {
            fields.add("name");
        }

        StringBuilder fieldDecls = new StringBuilder();
        StringBuilder fieldInits = new StringBuilder();
        StringBuilder binderBindings = new StringBuilder();
        for (String f : fields) {
            String camel = toCamelCase(f);
            fieldDecls.append("    private final TextField %sField = new TextField(\"%s\");\n"
                    .formatted(camel, f));
            fieldInits.append("        addField(%sField);\n".formatted(camel));
            AppComponentStyles_textField(camel, binderBindings);
        }

        return """
                package com.backendmcp.vaadin.component;

                import com.backendmcp.vaadin.theme.AppComponentStyles;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.textfield.TextField;
                import com.vaadin.flow.data.binder.Binder;

                /**
                 * CRUD form for %s entities with Binder integration.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_components tool.
                 * Review and customize before production use.
                 */
                public class %sForm extends VerticalLayout {

                    %s
                    private final Binder<%s> binder = new Binder<>(%s.class);
                    private final Button saveButton = new Button("Save");
                    private final Button cancelButton = new Button("Cancel");

                    public %sForm() {
                        AppComponentStyles.surfaceCard(this);
                        setWidthFull();
                        setPadding(false);
                        setSpacing(false);

                        %s

                        binder.bindInstanceFields(this);

                        saveButton.addClickListener(e -> {
                            if (binder.validate().isOk() && saveHandler != null) {
                                saveHandler.run(binder.getBean());
                            }
                        });
                        cancelButton.addClickListener(e -> {
                            if (cancelHandler != null) {
                                cancelHandler.run();
                            }
                        });

                        ButtonBar actions = new ButtonBar(saveButton, cancelButton);
                        addField(actions);
                    }

                    private void addField(Component component) {
                        // Add to form body - override in subclass or use add() directly
                    }

                    public void setBean(%s bean) {
                        binder.setBean(bean);
                    }

                    public %s getBean() {
                        return binder.getBean();
                    }

                    public void setSaveHandler(java.util.function.Consumer<%s> handler) {
                        this.saveHandler = handler;
                    }

                    public void setCancelHandler(java.lang.Runnable handler) {
                        this.cancelHandler = handler;
                    }

                    private java.util.function.Consumer<%s> saveHandler;
                    private java.lang.Runnable cancelHandler;
                }
                """.formatted(className, className,
                        fieldDecls, entityName != null ? entityName : className,
                        entityName != null ? entityName : className,
                        className, fieldInits,
                        entityName != null ? entityName : className,
                        entityName != null ? entityName : className,
                        entityName != null ? entityName : className,
                        entityName != null ? entityName : className);
    }

    private static void AppComponentStyles_textField(String camel, StringBuilder sb) {
        sb.append("        AppComponentStyles.textFieldInput(%sField);\n".formatted(camel));
    }

    private static String generateEntityDetailView(String className, DtoDefinition dto, String entityName,
                                                   BackendModel model) {
        List<String> fields = new ArrayList<>();
        if (dto != null) {
            for (var f : dto.fields()) {
                fields.add(f.fieldName());
            }
        } else {
            for (var ef : model.entityFields()) {
                if (ef.entityClass().equals(entityName)) {
                    fields.add(ef.fieldName());
                }
            }
        }
        if (fields.isEmpty()) {
            fields.add("name");
        }

        StringBuilder fieldRows = new StringBuilder();
        for (String f : fields) {
            String camel = toCamelCase(f);
            String capitalized = Character.toUpperCase(camel.charAt(0)) + camel.substring(1);
            fieldRows.append("""
                        addRow("%s", item.get%s() != null ? item.get%s().toString() : "-");
                        """.formatted(f, capitalized, camel));
        }

        return """
                package com.backendmcp.vaadin.component;

                import com.backendmcp.vaadin.theme.AppComponentStyles;
                import com.vaadin.flow.component.html.Div;
                import com.vaadin.flow.component.html.Span;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;

                /**
                 * Read-only detail view for %s entities.
                 * <p>
                 * Generated by backend-mcp generate_vaadin_components tool.
                 * Review and customize before production use.
                 */
                public class %sDetailView extends VerticalLayout {

                    private final Div content;

                    public %sDetailView() {
                        AppComponentStyles.elevationCard(this);
                        setWidthFull();
                        setPadding(false);
                        setSpacing(false);

                        content = new Div();
                        content.setWidthFull();

                        add(content);
                        setFlexGrow(1, content);
                    }

                    public void setItem(%s item) {
                        content.removeAll();
                        Span title = new Span("%s Details");
                        title.getStyle()
                            .set("font-size", "var(--app-h3-size)")
                            .set("font-weight", "600")
                            .set("color", "var(--app-on-surface)")
                            .set("margin-bottom", "var(--app-space-2)");
                        content.add(title);

                        %s
                    }
                }
                """.formatted(className, className, className,
                        entityName != null ? entityName : className,
                        className,
                        fieldRows);
    }

    private static String simpleName(String fqn) {
        int lastDot = fqn.lastIndexOf('.');
        return lastDot >= 0 ? fqn.substring(lastDot + 1) : fqn;
    }

    private static String findEntityName(DtoDefinition dto, BackendModel model) {
        String dtoSimple = simpleName(dto.className());
        // Try to find matching entity by stripping "Dto" suffix
        String candidate = dtoSimple.endsWith("Dto")
                ? dtoSimple.substring(0, dtoSimple.length() - 3)
                : dtoSimple;
        for (var ef : model.entityFields()) {
            if (ef.entityClass().equals(candidate)) {
                return candidate;
            }
        }
        return candidate;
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
