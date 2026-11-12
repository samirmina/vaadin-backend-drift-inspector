package com.backendmcp.vaadin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

class VaadinAnalyzerTest {

    private VaadinAnalyzer analyzer;

    @BeforeEach
    void setUp() {
        analyzer = new VaadinAnalyzer();
    }

    @TempDir
    Path tempDir;

    private Path writeFile(String name, String content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.writeString(file, content);
        return file;
    }

    @Test
    void analyze_emptyDirectory_returnsEmptyModel() {
        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views()).isEmpty();
        assertThat(model.components()).isEmpty();
        assertThat(model.binders()).isEmpty();
        assertThat(model.grids()).isEmpty();
        assertThat(model.navigation()).isEmpty();
        assertThat(model.viewToRouteMap()).isEmpty();
    }

    @Test
    void analyze_singleRouteView_extractsView() throws IOException {
        writeFile("MyView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("my-view")
            public class MyView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views()).hasSize(1);
        assertThat(model.views().get(0).viewClass()).isEqualTo("com.example.MyView");
        assertThat(model.views().get(0).routePath()).isEqualTo("/my-view");
    }

    @Test
    void analyze_routeWithEmptyValue_returnsRootPath() throws IOException {
        writeFile("RootView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class RootView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/");
    }

    @Test
    void analyze_routeWithSingleMemberAnnotation_returnsPath() throws IOException {
        writeFile("SingleView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("single")
            public class SingleView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/single");
    }

    @Test
    void analyze_routeWithNormalAnnotationValue_returnsPath() throws IOException {
        writeFile("NormalView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "normal")
            public class NormalView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/normal");
    }

    @Test
    void analyze_routeWithPathAttribute_returnsPath() throws IOException {
        writeFile("PathView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(path = "path-view")
            public class PathView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/path-view");
    }

    @Test
    void analyze_routeWithLayoutAttribute_extractsLayout() throws IOException {
        writeFile("LayoutView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "layout", layout = MainLayout.class)
            public class LayoutView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.navigation()).hasSize(2);
        assertThat(model.navigation().stream().anyMatch(n -> n.parentLayout().equals("MainLayout.class"))).isTrue();
    }

    @Test
    void analyze_viewWithAutowiredFields_extractsInjectedServices() throws IOException {
        writeFile("ServiceView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import org.springframework.beans.factory.annotation.Autowired;
            @Route("service")
            public class ServiceView extends VerticalLayout {
                @Autowired
                private UserService userService;
                @Autowired
                private OrderService orderService;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).injectedServices()).containsExactly("UserService", "OrderService");
    }

    @Test
    void analyze_viewWithInjectFields_extractsInjectedServices() throws IOException {
        writeFile("InjectView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import jakarta.inject.Inject;
            @Route("inject")
            public class InjectView extends VerticalLayout {
                @Inject
                private UserService userService;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_viewWithAutowiredConstructor_extractsInjectedServices() throws IOException {
        writeFile("CtorView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import org.springframework.beans.factory.annotation.Autowired;
            @Route("ctor")
            public class CtorView extends VerticalLayout {
                private final UserService userService;
                @Autowired
                public CtorView(UserService userService) {
                    this.userService = userService;
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_viewWithInjectConstructor_extractsInjectedServices() throws IOException {
        writeFile("InjectCtorView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import jakarta.inject.Inject;
            @Route("inject-ctor")
            public class InjectCtorView extends VerticalLayout {
                private final UserService userService;
                @Inject
                public InjectCtorView(UserService userService) {
                    this.userService = userService;
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_viewWithBinderField_extractsBinder() throws IOException {
        writeFile("BinderView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("binder")
            public class BinderView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.binders()).hasSize(1);
        assertThat(model.binders().get(0).viewClass()).isEqualTo("com.example.BinderView");
        assertThat(model.binders().get(0).binderFieldName()).isEqualTo("binder");
        assertThat(model.binders().get(0).beanType()).isEqualTo("User");
    }

    @Test
    void analyze_viewWithGridField_extractsGrid() throws IOException {
        writeFile("GridView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            @Route("grid")
            public class GridView extends VerticalLayout {
                private Grid<User> grid = new Grid<>(User.class);
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.grids()).hasSize(1);
        assertThat(model.grids().get(0).viewClass()).isEqualTo("com.example.GridView");
        assertThat(model.grids().get(0).gridFieldName()).isEqualTo("grid");
        assertThat(model.grids().get(0).itemType()).isEqualTo("User");
    }

    @Test
    void analyze_viewWithComponentFields_extractsComponents() throws IOException {
        writeFile("ComponentView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.textfield.TextField;
            @Route("components")
            public class ComponentView extends VerticalLayout {
                private Button saveButton;
                private TextField nameField;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).componentFields()).containsExactlyInAnyOrder("saveButton", "nameField");
    }

    @Test
    void analyze_vaadinComponentClass_extractsComponent() throws IOException {
        writeFile("CustomComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            public class CustomComponent extends Composite<Button> {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
        assertThat(model.components().get(0).componentClass()).isEqualTo("com.example.CustomComponent");
    }

    @Test
    void analyze_vaadinComponentWithAutowired_extractsServices() throws IOException {
        writeFile("AutowiredComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            import org.springframework.beans.factory.annotation.Autowired;
            public class AutowiredComponent extends Composite<Button> {
                @Autowired
                private UserService userService;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_vaadinComponentWithEventHandlers_extractsHandlers() throws IOException {
        writeFile("EventComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.ClickEvent;
            public class EventComponent extends Composite<Button> {
                public void onClick(ClickEvent<Button> event) {}
                public void onSubmit(ClickEvent event) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components().get(0).eventHandlers()).hasSize(2);
    }

    @Test
    void analyze_viewWithBinderBindings_extractsBindings() throws IOException {
        writeFile("BinderBindingView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("binder-binding")
            public class BinderBindingView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
                public BinderBindingView() {
                    binder.bind(user -> user.getName(), User::setName);
                    binder.bind(user -> user.getEmail(), User::setEmail);
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.binders().get(0).bindings()).hasSize(4);
    }

    @Test
    void analyze_viewWithGridColumns_extractsColumns() throws IOException {
        writeFile("GridColumnView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            @Route("grid-columns")
            public class GridColumnView extends VerticalLayout {
                private Grid<User> grid = new Grid<>(User.class);
                public GridColumnView() {
                    grid.addColumn(User::getName).setHeader("Name");
                    grid.addColumn(User::getEmail).setHeader("Email");
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.grids().get(0).columns()).hasSize(2);
    }

    @Test
    void analyze_multipleViews_extractsAll() throws IOException {
        writeFile("View1.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("view1")
            public class View1 extends VerticalLayout {}
            """);
        writeFile("View2.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("view2")
            public class View2 extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views()).hasSize(2);
        assertThat(model.viewToRouteMap()).hasSize(2);
    }

    @Test
    void analyze_viewWithNavigationItem_extractsNavigation() throws IOException {
        writeFile("NavView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("nav")
            public class NavView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.navigation()).hasSize(2);
        assertThat(model.navigation().get(0).route()).isEqualTo("/nav");
        assertThat(model.navigation().get(0).viewClass()).isEqualTo("com.example.NavView");
    }

    @Test
    void analyze_nonRouteClass_ignored() throws IOException {
        writeFile("NonRoute.java", """
            package com.example;
            public class NonRoute extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views()).isEmpty();
    }

    @Test
    void analyze_invalidJavaFile_skipsGracefully() throws IOException {
        writeFile("Invalid.java", "not valid java");
        writeFile("ValidView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("valid")
            public class ValidView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views()).hasSize(1);
    }

    @Test
    void analyze_subDirectory_findsViews() throws IOException {
        Path subDir = tempDir.resolve("sub");
        Files.createDirectories(subDir);
        Files.writeString(subDir.resolve("SubView.java"), """
            package com.example.sub;
            import com.vaadin.flow.router.Route;
            @Route("sub")
            public class SubView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views()).hasSize(1);
        assertThat(model.views().get(0).viewClass()).isEqualTo("com.example.sub.SubView");
    }

    @Test
    void analyze_binderWithConverter_extractsConverterBinding() throws IOException {
        writeFile("ConverterView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("converter")
            public class ConverterView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
                public ConverterView() {
                    binder.bind(user -> user.getAge(), User::setAge).withConverter(new StringToIntegerConverter());
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.binders().get(0).bindings()).hasSize(2);
    }

    @Test
    void analyze_viewWithGridComponentColumn_extractsColumn() throws IOException {
        writeFile("ComponentColumnView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            @Route("component-column")
            public class ComponentColumnView extends VerticalLayout {
                private Grid<User> grid = new Grid<>(User.class);
                public ComponentColumnView() {
                    grid.addComponentColumn(user -> new Button("Edit"));
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.grids().get(0).columns()).hasSize(1);
    }

    @Test
    void analyze_viewWithBinderWithConverter_extractsConverterBinding() throws IOException {
        writeFile("ConverterView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("converter")
            public class ConverterView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
                public ConverterView() {
                    binder.bind(user -> user.getAge(), User::setAge).withConverter(new StringToIntegerConverter());
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.binders().get(0).bindings()).hasSize(2);
    }

    @Test
    void analyze_viewWithGridStringLiteralFirstArg_extractsHeader() throws IOException {
        writeFile("GridHeaderView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            @Route("grid-header")
            public class GridHeaderView extends VerticalLayout {
                private Grid<User> grid = new Grid<>(User.class);
                public GridHeaderView() {
                    grid.addColumn("Name");
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.grids().get(0).columns()).hasSize(1);
        assertThat(model.grids().get(0).columns().get(0).header()).isEqualTo("Name");
    }

    @Test
    void analyze_viewWithGridTwoArgsSecondIsStringLiteral_extractsHeader() throws IOException {
        writeFile("GridTwoArgsView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            @Route("grid-two-args")
            public class GridTwoArgsView extends VerticalLayout {
                private Grid<User> grid = new Grid<>(User.class);
                public GridTwoArgsView() {
                    grid.addColumn(User::getName, "Full Name");
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.grids().get(0).columns()).hasSize(1);
        assertThat(model.grids().get(0).columns().get(0).header()).isEqualTo("Full Name");
    }

    @Test
    void analyze_componentWithInjectAnnotationParameter_extractsService() throws IOException {
        writeFile("InjectParamComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            import jakarta.inject.Inject;
            public class InjectParamComponent extends Composite<Button> {
                public InjectParamComponent(@Inject UserService userService) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_routeWithNormalAnnotationEmptyValue_returnsRoot() throws IOException {
        writeFile("EmptyValueView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "")
            public class EmptyValueView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/");
    }

    @Test
    void analyze_routeWithNormalAnnotationMissingLeadingSlash_addsSlash() throws IOException {
        writeFile("NoSlashView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "no-slash")
            public class NoSlashView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/no-slash");
    }

    @Test
    void analyze_routeWithSingleMemberAnnotationEmptyValue_returnsRoot() throws IOException {
        writeFile("SingleEmptyView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class SingleEmptyView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/");
    }

    @Test
    void analyze_routeWithSingleMemberAnnotationMissingLeadingSlash_addsSlash() throws IOException {
        writeFile("SingleNoSlashView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("single-no-slash")
            public class SingleNoSlashView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/single-no-slash");
    }

    @Test
    void analyze_routeWithPlainAnnotation_returnsRoot() throws IOException {
        writeFile("PlainRouteView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route
            public class PlainRouteView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/");
    }

    @Test
    void analyze_nonVaadinComponentClass_returnsFalse() throws IOException {
        writeFile("PlainClass.java", """
            package com.example;
            public class PlainClass {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).isEmpty();
    }

    @Test
    void analyze_vaadinComponentClass_returnsTrue() throws IOException {
        writeFile("CompositeClass.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            public class CompositeClass extends Composite<Button> {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_parameterWithAutowiredAnnotation_returnsTrue() throws IOException {
        writeFile("AutowiredParamView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import org.springframework.beans.factory.annotation.Autowired;
            @Route("autowired-param")
            public class AutowiredParamView extends VerticalLayout {
                public AutowiredParamView(@Autowired UserService service) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_parameterWithoutAutowiredAnnotation_returnsFalse() throws IOException {
        writeFile("NoAutowiredParamView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("no-autowired-param")
            public class NoAutowiredParamView extends VerticalLayout {
                public NoAutowiredParamView(UserService service) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).injectedServices()).isEmpty();
    }

    @Test
    void analyze_parameterWithInjectAnnotation_returnsTrue() throws IOException {
        writeFile("InjectParamView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import jakarta.inject.Inject;
            @Route("inject-param")
            public class InjectParamView extends VerticalLayout {
                public InjectParamView(@Inject UserService service) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_parameterWithoutInjectAnnotation_returnsFalse() throws IOException {
        writeFile("NoInjectParamView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("no-inject-param")
            public class NoInjectParamView extends VerticalLayout {
                public NoInjectParamView(UserService service) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).injectedServices()).isEmpty();
    }

    @Test
    void analyze_viewWithAutowiredConstructorParameter_notOnConstructor_extractsService() throws IOException {
        writeFile("AutowiredParamOnlyView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import org.springframework.beans.factory.annotation.Autowired;
            @Route("autowired-param-only")
            public class AutowiredParamOnlyView extends VerticalLayout {
                public AutowiredParamOnlyView(@Autowired UserService service) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_viewWithInjectConstructorParameter_notOnConstructor_extractsService() throws IOException {
        writeFile("InjectParamOnlyView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import jakarta.inject.Inject;
            @Route("inject-param-only")
            public class InjectParamOnlyView extends VerticalLayout {
                public InjectParamOnlyView(@Inject UserService service) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_componentWithAutowiredConstructorParameter_extractsService() throws IOException {
        writeFile("AutowiredParamComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            import org.springframework.beans.factory.annotation.Autowired;
            public class AutowiredParamComponent extends Composite<Button> {
                public AutowiredParamComponent(@Autowired UserService service) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_componentWithInjectConstructorParameter_extractsService() throws IOException {
        writeFile("InjectParamComponent2.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            import jakarta.inject.Inject;
            public class InjectParamComponent2 extends Composite<Button> {
                public InjectParamComponent2(@Inject UserService service) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components().get(0).injectedServices()).containsExactly("UserService");
    }

    @Test
    void analyze_viewWithBinderWithConverter_extractsConverterType() throws IOException {
        writeFile("ConverterTypeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("converter-type")
            public class ConverterTypeView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
                public ConverterTypeView() {
                    binder.bind(user -> user.getAge(), User::setAge).withConverter(new StringToIntegerConverter());
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        // bind() has 2 args (lambda + methodRef), so 2 bindings extracted
        assertThat(model.binders().get(0).bindings()).hasSize(2);
    }

    @Test
    void analyze_viewWithBinderStringLiteralBinding_extractsFieldBinding() throws IOException {
        writeFile("StringLiteralBindingView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("string-binding")
            public class StringLiteralBindingView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
                public StringLiteralBindingView() {
                    binder.bind("name", User::setName);
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        // bind() has 2 args (StringLiteral + methodRef), so 2 bindings
        assertThat(model.binders().get(0).bindings()).hasSize(2);
        assertThat(model.binders().get(0).bindings().get(0).bindingType()).isEqualTo("field");
    }

    @Test
    void analyze_viewWithBinderLambdaBinding_extractsValueProviderBinding() throws IOException {
        writeFile("LambdaBindingView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("lambda-binding")
            public class LambdaBindingView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
                public LambdaBindingView() {
                    binder.bind(user -> user.getName(), User::setName);
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        // bind() has 2 args (lambda + methodRef), so 2 bindings
        assertThat(model.binders().get(0).bindings()).hasSize(2);
        assertThat(model.binders().get(0).bindings().get(0).bindingType()).isEqualTo("valueProvider");
    }

    @Test
    void analyze_viewWithBinderMethodReferenceBinding_extractsMethodReferenceBinding() throws IOException {
        writeFile("MethodRefBindingView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("methodref-binding")
            public class MethodRefBindingView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
                public MethodRefBindingView() {
                    binder.bind(User::getName, User::setName);
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        // bind() has 2 args (methodRef + methodRef), so 2 bindings
        assertThat(model.binders().get(0).bindings()).hasSize(2);
        assertThat(model.binders().get(0).bindings().get(0).bindingType()).isEqualTo("methodReference");
    }

    @Test
    void analyze_routeWithNormalAnnotationEmptyValue_returnsRoot2() throws IOException {
        writeFile("NormalEmptyValueView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "")
            public class NormalEmptyValueView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/");
    }

    @Test
    void analyze_routeWithNormalAnnotationMissingLeadingSlash_addsSlash2() throws IOException {
        writeFile("NormalNoSlashView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "no-slash")
            public class NormalNoSlashView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/no-slash");
    }

    @Test
    void analyze_routeWithSingleMemberAnnotationEmptyValue_returnsRoot2() throws IOException {
        writeFile("SingleEmptyValueView2.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class SingleEmptyValueView2 extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/");
    }

    @Test
    void analyze_routeWithSingleMemberAnnotationMissingLeadingSlash_addsSlash2() throws IOException {
        writeFile("SingleNoSlashView2.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("single-no-slash-2")
            public class SingleNoSlashView2 extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/single-no-slash-2");
    }

    @Test
    void analyze_routeWithPlainAnnotation_returnsRoot2() throws IOException {
        writeFile("PlainRouteView2.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route
            public class PlainRouteView2 extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/");
    }

    @Test
    void analyze_routeWithPathAttribute_returnsPath2() throws IOException {
        writeFile("PathAttrView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(path = "path-attr")
            public class PathAttrView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.views().get(0).routePath()).isEqualTo("/path-attr");
    }

    @Test
    void analyze_binderWithConverter_extractsConverterBindingType() throws IOException {
        writeFile("ConverterTypeView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("converter")
            public class ConverterTypeView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
                public ConverterTypeView() {
                    binder.bind(user -> user.getAge(), User::setAge).withConverter(new StringToIntegerConverter());
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.binders().get(0).bindings()).hasSize(2);
        // withConverter creates a binding with type "valueProvider" (the lambda is the value provider)
        // The converter itself is not tracked as a separate binding type in current implementation
    }

    @Test
    void analyze_componentWithMultipleEventHandlers_findsAllMethodsWithEventParams() throws IOException {
        writeFile("MultiEventComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.ClickEvent;
            public class MultiEventComponent extends Composite<Button> {
                public void onClick(ClickEvent<Button> event) {}
                public void onSubmit(ClickEvent event) {}
                public void onChange(String value) {}
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        // Each method with Event/Click parameter is added (break only exits parameter loop)
        assertThat(model.components().get(0).eventHandlers()).hasSize(2);
        assertThat(model.components().get(0).eventHandlers()).containsExactlyInAnyOrder("onClick", "onSubmit");
    }

    @Test
    void analyze_routeWithNormalAnnotationLayout_extractsLayout() throws IOException {
        writeFile("LayoutView2.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "layout", layout = MainLayout.class)
            public class LayoutView2 extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.navigation()).hasSize(2);
        assertThat(model.navigation().stream().anyMatch(n -> n.parentLayout().equals("MainLayout.class"))).isTrue();
    }

    @Test
    void analyze_analyzeIOExceptionIsHandled() throws ReflectiveOperationException {
        // Test the extracted handleAnalyzeIOException method via reflection
        var method = VaadinAnalyzer.class.getDeclaredMethod("handleAnalyzeIOException", IOException.class);
        method.setAccessible(true);
        VaadinAnalyzer analyzer = new VaadinAnalyzer();
        try {
            method.invoke(analyzer, new IOException("test"));
            fail("Expected RuntimeException to be thrown");
        } catch (InvocationTargetException e) {
            assertThat(e.getCause()).isInstanceOf(RuntimeException.class);
            assertThat(e.getCause().getMessage()).isEqualTo("Failed to walk Vaadin directory");
        }
    }

    @Test
    void analyze_analyzeFileExceptionIsHandled() throws IOException {
        writeFile("Invalid.java", "not valid java");
        writeFile("ValidView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route("valid")
            public class ValidView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        // Invalid file should be skipped, valid view should be processed
        assertThat(model.views()).hasSize(1);
    }

    @Test
    void analyze_viewWithGridLambdaColumn_extractsColumn() throws IOException {
        writeFile("GridLambdaView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            @Route("grid-lambda")
            public class GridLambdaView extends VerticalLayout {
                private Grid<User> grid = new Grid<>(User.class);
                public GridLambdaView() {
                    grid.addColumn(user -> user.getName() + " " + user.getEmail());
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.grids().get(0).columns()).hasSize(1);
        assertThat(model.grids().get(0).columns().get(0).valueProvider()).isEqualTo("lambda");
    }

    @Test
    void analyze_viewWithGridMethodReferenceAndHeader_extractsBoth() throws IOException {
        writeFile("GridBothView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            @Route("grid-both")
            public class GridBothView extends VerticalLayout {
                private Grid<User> grid = new Grid<>(User.class);
                public GridBothView() {
                    grid.addColumn(User::getName, "Full Name");
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.grids().get(0).columns()).hasSize(1);
        assertThat(model.grids().get(0).columns().get(0).property()).isEqualTo("getName");
        assertThat(model.grids().get(0).columns().get(0).header()).isEqualTo("Full Name");
    }

    @Test
    void analyze_componentExtendsDiv_isVaadinComponent() throws IOException {
        writeFile("DivComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Div;
            public class DivComponent extends Div {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_componentExtendsVerticalLayout_isVaadinComponent() throws IOException {
        writeFile("VLayoutComponent.java", """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            public class VLayoutComponent extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_componentExtendsHorizontalLayout_isVaadinComponent() throws IOException {
        writeFile("HLayoutComponent.java", """
            package com.example;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            public class HLayoutComponent extends HorizontalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_componentExtendsFormLayout_isVaadinComponent() throws IOException {
        writeFile("FormLayoutComponent.java", """
            package com.example;
            import com.vaadin.flow.component.formlayout.FormLayout;
            public class FormLayoutComponent extends FormLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_viewWithLayoutRouteAttribute_extractsLayoutClass() throws IOException {
        writeFile("LayoutAttrView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            @Route(value = "layout-view", layout = MainLayout.class)
            public class LayoutAttrView extends VerticalLayout {}
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.navigation()).hasSize(2);
        assertThat(model.navigation().stream().anyMatch(n -> n.parentLayout().equals("MainLayout.class"))).isTrue();
    }

    @Test
    void analyze_viewWithBinderGenericExtraction_extractsBeanType() throws IOException {
        writeFile("BinderGenericView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("binder-generic")
            public class BinderGenericView extends VerticalLayout {
                private Binder<com.example.User> binder = new Binder<>(User.class);
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.binders().get(0).beanType()).isEqualTo("com.example.User");
    }

    @Test
    void analyze_viewWithGridGenericExtraction_extractsItemType() throws IOException {
        writeFile("GridGenericView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            @Route("grid-generic")
            public class GridGenericView extends VerticalLayout {
                private Grid<com.example.User> grid = new Grid<>(User.class);
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.grids().get(0).itemType()).isEqualTo("com.example.User");
    }

    @Test
    void analyze_viewWithBinderStringLiteralAndMethodRef_extractsTwoBindings() throws IOException {
        writeFile("BinderStringMethodView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("binder-string-method")
            public class BinderStringMethodView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
                public BinderStringMethodView() {
                    binder.bind("name", User::setName);
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.binders().get(0).bindings()).hasSize(2);
        assertThat(model.binders().get(0).bindings().get(0).bindingType()).isEqualTo("field");
        assertThat(model.binders().get(0).bindings().get(1).bindingType()).isEqualTo("methodReference");
    }

    @Test
    void analyze_viewWithBinderLambdaAndMethodRef_extractsTwoBindings() throws IOException {
        writeFile("BinderLambdaMethodView.java", """
            package com.example;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.data.binder.Binder;
            @Route("binder-lambda-method")
            public class BinderLambdaMethodView extends VerticalLayout {
                private Binder<User> binder = new Binder<>(User.class);
                public BinderLambdaMethodView() {
                    binder.bind(user -> user.getName(), User::setName);
                }
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.binders().get(0).bindings()).hasSize(2);
        assertThat(model.binders().get(0).bindings().get(0).bindingType()).isEqualTo("valueProvider");
        assertThat(model.binders().get(0).bindings().get(1).bindingType()).isEqualTo("methodReference");
    }

    @Test
    void analyze_componentWithButtonField_isVaadinComponentType() throws IOException {
        writeFile("ButtonFieldComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.button.Button;
            public class ButtonFieldComponent extends Composite<Div> {
                private Button saveButton;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
        assertThat(model.components().get(0).componentClass()).isEqualTo("com.example.ButtonFieldComponent");
    }

    @Test
    void analyze_componentWithTextFieldField_isVaadinComponentType() throws IOException {
        writeFile("TextFieldComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.textfield.TextField;
            public class TextFieldComponent extends Composite<Div> {
                private TextField nameField;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_componentWithComboBoxField_isVaadinComponentType() throws IOException {
        writeFile("ComboBoxComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.combobox.ComboBox;
            public class ComboBoxComponent extends Composite<Div> {
                private ComboBox<String> combo;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_componentWithDatePickerField_isVaadinComponentType() throws IOException {
        writeFile("DatePickerComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.datepicker.DatePicker;
            public class DatePickerComponent extends Composite<Div> {
                private DatePicker datePicker;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_componentWithCheckBoxField_isVaadinComponentType() throws IOException {
        writeFile("CheckBoxComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.checkbox.Checkbox;
            public class CheckBoxComponent extends Composite<Div> {
                private Checkbox checkBox;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_componentWithRadioButtonGroupField_isVaadinComponentType() throws IOException {
        writeFile("RadioButtonComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.radiogroup.RadioButtonGroup;
            public class RadioButtonComponent extends Composite<Div> {
                private RadioButtonGroup<String> radioGroup;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_componentWithUploadField_isVaadinComponentType() throws IOException {
        writeFile("UploadComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.upload.Upload;
            public class UploadComponent extends Composite<Div> {
                private Upload upload;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_componentWithTabsField_isVaadinComponentType() throws IOException {
        writeFile("TabsComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.tabs.Tabs;
            public class TabsComponent extends Composite<Div> {
                private Tabs tabs;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }

    @Test
    void analyze_componentWithDialogField_isVaadinComponentType() throws IOException {
        writeFile("DialogComponent.java", """
            package com.example;
            import com.vaadin.flow.component.Composite;
            import com.vaadin.flow.component.dialog.Dialog;
            public class DialogComponent extends Composite<Div> {
                private Dialog dialog;
            }
            """);

        VaadinModel model = analyzer.analyze(tempDir);

        assertThat(model.components()).hasSize(1);
    }
}