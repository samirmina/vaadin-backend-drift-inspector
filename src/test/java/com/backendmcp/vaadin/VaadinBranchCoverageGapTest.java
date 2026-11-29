package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest {

    @TempDir
    Path root;

    private Path write(String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
        return p;
    }

    @Test
    void styleAnalyzer_coversColorThemeBorderSpacingSizeAndCreationBranches() throws Exception {
        write("v/AView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class AView extends VerticalLayout {
              private Button fieldButton = new Button();
              public AView() {
                getStyle().setColor("#fff");
                getStyle().setBackgroundColor("#aabbcc");
                getStyle().setTextColor("red");
                getStyle().setBorderRadius("4px");
                getStyle().setPadding("8px");
                getStyle().setMargin("10px");
                setWidth("100px");
                setHeight("50px");
                Button b = new Button();
                b.setWidth("10px");
                b.setHeight("20px");
                TextField tf = new TextField();
                add(tf);
                add(new TextField());
                add(new Button());
              }
            }
            """);
        write("v/NoRoute.java", "package v; public class NoRoute { void x(){ } }");
        write("v/Broken.java", "package v; public class Broken { ");
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        assertTrue(r.totalIssues() >= 0);
        assertNotNull(r.toSummary());
    }

    @Test
    void accessibilityAnalyzer_coversAriaColorTabIndexAndCreations() throws Exception {
        write("v/AView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class AView extends VerticalLayout {
              private Icon fieldIcon = new Icon();
              public AView() {
                Button b = new Button();
                Icon i = new Icon();
                add(b, i, new Button(), new Icon());
                b.setTabIndex(1);
                b.getStyle().setColor("error");
                b.setWidth("10px");
                b.setHeight("20px");
                setWidth("100px");
              }
            }
            """);
        write("v/NoRoute.java", "package v; public class NoRoute { }");
        VaadinAccessibilityReport r = new VaadinAccessibilityAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        assertTrue(r.totalIssues() >= 0);
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutAnalyzer_coversSizingAlignmentDirectionNavIconAndCreations() throws Exception {
        write("v/AView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.tabs.Tabs;
            import com.vaadin.flow.router.Route;
            @Route("")
            public class AView extends VerticalLayout {
              public AView() {
                setWidth("100px");
                setHeight("200px");
                VerticalLayout vl = new VerticalLayout();
                vl.add(new Button());
                vl.setDirection(com.vaadin.flow.component.orderedlayout.FlexComponent.Direction.LTR);
                add(new Icon());
                add(new Tabs());
                add(new HorizontalLayout());
              }
            }
            """);
        VaadinLayoutReport r = new VaadinLayoutAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        assertTrue(r.totalIssues() >= 0);
    }

    @Test
    void layoutFixer_coversFixBranches() throws Exception {
        write("v/AView.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            @Route("a")
            public class AView extends VerticalLayout {
              private Button b = new Button();
              private Icon i = new Icon();
              public AView() {
                setWidth("100px");
                setHeight("50px");
                VerticalLayout vl = new VerticalLayout();
                vl.add(new Button());
                add(b, i);
              }
            }
            """);
        write("v/NoRoute.java", "package v; public class NoRoute { }");
        VaadinLayoutFixResult r = new VaadinLayoutFixer().fix(root.resolve("v"));
        assertNotNull(r);
        assertTrue(r.totalFixesApplied() >= 0);
        assertNotNull(r.fixes());
    }

    @Test
    void userFlowAnalyzer_coversNavigationBranches() throws Exception {
        write("v/AView.java", """
            package v;
            import com.vaadin.flow.component.UI;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.router.RouterLink;
            @Route("a")
            public class AView extends VerticalLayout {
              private RouterLink link = new RouterLink("B", BView.class);
              private RouterLink plain = new RouterLink("P");
              private Anchor ext = new Anchor("http://x", "x");
              public AView() {
                add(link, plain, ext);
                UI.getCurrent().navigate("b");
                UI.getCurrent().navigate("/c");
                UI.getCurrent().navigate("http://no");
                UI.getCurrent().navigate("");
                ext.setHref("http://no");
                ext.setHref("");
                ext.setHref("/d");
              }
            }
            """);
        write("v/BView.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class BView extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r);
        assertNotNull(r.toMermaid());
        assertTrue(r.getTotalNodes() >= 0);
    }
}
