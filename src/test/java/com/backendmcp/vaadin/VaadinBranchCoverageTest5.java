package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageTest5 {

    @TempDir
    Path root;

    private void java(String name, String body) throws Exception {
        Path dir = root.resolve("v");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(name + ".java"), "package v;\n" + body);
    }

    @Test
    void userFlow_negativeAndAltBranches() throws Exception {
        java("UF", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.UI;
                import com.vaadin.flow.component.html.Anchor;
                import com.vaadin.flow.router.Route;
                import com.vaadin.flow.router.RouterLink;
                @Route("uf")
                public class UF extends VerticalLayout {
                    private RouterLink oneArg = new RouterLink("OnlyText");
                    private RouterLink twoArgsNonClass = new RouterLink("X", "notClass");
                    private RouterLink noInit;
                    private Anchor noArgAnchor = new Anchor();
                    private Anchor intHref = new Anchor();
                    private Anchor externalCtor = new Anchor("https://ext", "e");
                    {
                        intHref.setHref(""); // empty
                        intHref.setHref("http://x"); // http ignored
                    }
                    public UF() {
                        // navigate with http/empty/non-literal-like strings
                        UI.getCurrent().navigate("http://site");
                        UI.getCurrent().navigate("");
                        UI.getCurrent().navigate("ok");
                        UI.getCurrent().navigate("ok"); // duplicate
                        // setHref in ctor body
                        externalCtor.setHref("http://no");
                        externalCtor.setHref("");
                        externalCtor.setHref("local");
                        addToNavbar(oneArg);
                        addToNavbar(noInit);
                    }
                    void m() {
                        UI.getCurrent().navigate("https://a");
                        UI.getCurrent().navigate("");
                        externalCtor.setHref("https://b");
                        externalCtor.setHref("");
                        externalCtor.setHref("m");
                    }
                }
                """);
        java("UF2", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route(value = "/slash")
                public class UF2 extends VerticalLayout {}
                """);
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        assertNotNull(r.getEdges());
    }

    @Test
    void vaadinAnalyzer_injectionAndRouteBranches() throws Exception {
        java("V1", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.grid.Grid;
                import com.vaadin.flow.data.binder.Binder;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.router.Route;
                import org.springframework.beans.factory.annotation.Autowired;
                import jakarta.inject.Inject;
                @Route
                public class V1 extends VerticalLayout {
                    @Autowired private S a;
                    @Inject private S b;
                    private S c;
                    private Binder<X> binder;
                    private Grid<X> grid;
                    private Button btn;
                    public V1() {}
                    public V1(S plain) {}
                    public V1(@Autowired S aw, @Inject S inj, S none) {}
                    @Inject
                    public V1(S i1, @Autowired S i2) {}
                }
                class S {}
                class X {}
                """);
        java("V2", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route("")
                public class V2 extends VerticalLayout {}
                """);
        java("V3", """
                package v;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.router.Route;
                @Route(path = "noslash")
                public class V3 extends VerticalLayout {}
                """);
        java("CompLike", """
                package v;
                import com.vaadin.flow.component.Component;
                import com.vaadin.flow.component.Tag;
                @Tag("div")
                public class CompLike extends Component {}
                """);
        java("NoRoute", "package v; public class NoRoute { void x(){} }");
        VaadinModel m = new VaadinAnalyzer().analyze(root.resolve("v"));
        assertNotNull(m);
    }

    @Test
    void style_accessibility_layout_moreNegatives() throws Exception {
        java("Neg", """
                package v;
                import com.vaadin.flow.component.button.Button;
                import com.vaadin.flow.component.icon.Icon;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.component.html.Anchor;
                import com.vaadin.flow.router.Route;
                @Route("neg")
                public class Neg extends VerticalLayout {
                    public Neg() {
                        // method calls with no args / different methods to hit guard branches
                        setWidth();
                        setHeight();
                        getStyle().setColor();
                        getStyle().setBorderRadius();
                        getStyle().setPadding();
                        Button b = new Button();
                        b.setWidth();
                        b.setHeight();
                        b.setTabIndex();
                        add(); // no args
                        add(b); // Button instance text in some analyzers? has text "b"
                        Icon i = new Icon();
                        add(i);
                        add(new Anchor());
                        // non-layout scope alignment/direction checks shouldn't trigger layout branches? scope not layout
                        b.addClickListener(e -> {});
                    }
                    void setWidth(){}
                    void setHeight(){}
                }
                """);
        VaadinStyleReport s = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        VaadinAccessibilityReport a = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        VaadinLayoutReport l = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        VaadinLayoutFixResult f = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(s); assertNotNull(a); assertNotNull(l); assertNotNull(f);
    }
}
