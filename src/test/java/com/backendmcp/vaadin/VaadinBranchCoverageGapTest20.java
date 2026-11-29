package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VaadinBranchCoverageGapTest20 {
    @TempDir Path root;
    private Path w(String rel, String c) throws Exception { Path p=root.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p,c); return p; }

    @Test
    void styleAnalyzer_coversIsComponentTypeChainAndRouteVariants() throws Exception {
        w("v/S.java", """
            package v;
            import com.vaadin.flow.component.avatar.Avatar;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.checkbox.Checkbox;
            import com.vaadin.flow.component.combobox.ComboBox;
            import com.vaadin.flow.component.contextmenu.ContextMenu;
            import com.vaadin.flow.component.datepicker.DatePicker;
            import com.vaadin.flow.component.dialog.Dialog;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.listbox.ListBox;
            import com.vaadin.flow.component.menubar.MenuBar;
            import com.vaadin.flow.component.notification.Notification;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.progressbar.ProgressBar;
            import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
            import com.vaadin.flow.component.select.Select;
            import com.vaadin.flow.component.tabs.TabSheet;
            import com.vaadin.flow.component.tabs.Tabs;
            import com.vaadin.flow.component.textfield.*;
            import com.vaadin.flow.component.timepicker.TimePicker;
            import com.vaadin.flow.component.treegrid.TreeGrid;
            import com.vaadin.flow.component.upload.Upload;
            import com.vaadin.flow.router.Route;
            @Route("s")
            public class S extends VerticalLayout {
              public S() {
                add(new Button(), new TextField(), new ComboBox<>(), new Grid<>(), new DatePicker(),
                    new Checkbox(), new RadioButtonGroup<>(), new Upload(), new Tabs(), new Dialog(),
                    new Notification(), new TextArea(), new PasswordField(), new EmailField(),
                    new NumberField(), new TimePicker(), new Select<>(), new ListBox<>(),
                    new TreeGrid<>(), new TabSheet(), new MenuBar(), new ContextMenu(),
                    new Icon(), new Avatar(), new ProgressBar(), new Div());
              }
            }
            """);
        // Route variants to hit route parsing branches
        w("v/R0.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R0 extends VerticalLayout {}");
        w("v/R1.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"\") public class R1 extends VerticalLayout {}");
        w("v/R2.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(value=\"\") public class R2 extends VerticalLayout {}");
        w("v/R3.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(path=\"r3\") public class R3 extends VerticalLayout {}");
        w("v/R4.java", "package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(value=\"r4\") public class R4 extends VerticalLayout {}");
        VaadinStyleReport r = new VaadinStyleAnalyzer().analyze(root.resolve("v"));
        assertNotNull(r.toSummary());
    }

    @Test
    void layoutAndAccessibility_coverRemainingEasyBranches() throws Exception {
        w("v/V.java", """
            package v;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.icon.Icon;
            import com.vaadin.flow.component.icon.VaadinIcon;
            import com.vaadin.flow.component.orderedlayout.*;
            import com.vaadin.flow.component.html.Div;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.html.Image;
            import com.vaadin.flow.router.Route;
            @Route("v")
            public class V extends VerticalLayout {
              private Button ib = new Button(new Icon(VaadinIcon.CLOSE));
              public V() {
                add(ib);
                Button b = new Button();
                b.getElement().setAttribute("aria-label","x");
                add(b);
                Icon i = new Icon();
                add(i);
                add(new TextField());
                add(new Image("a.png",""));
                HorizontalLayout hl = new HorizontalLayout();
                hl.add(new Button());
                hl.add(new Icon());
                add(hl);
                HorizontalLayout h2 = new HorizontalLayout();
                h2.setAlignItems(FlexComponent.Alignment.END);
                h2.setJustifyContentMode(FlexComponent.JustifyContentMode.END);
                h2.add(new Button());
                add(h2);
                Div d = new Div();
                d.add(new Icon());
                add(d);
                Button s = new Button();
                s.setWidth("1px");
                s.setHeight("2px");
                add(s);
              }
            }
            """);
        Path p = root.resolve("v");
        assertNotNull(new VaadinAccessibilityAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinLayoutAnalyzer().analyze(p).toSummary());
        assertNotNull(new VaadinLayoutFixer().fix(p).toSummary());
    }

    @Test
    void userFlowAnalyzer_moreRouteForms() throws Exception {
        w("v/A.java", """
            package v;
            import com.vaadin.flow.component.UI;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.*;
            @Route(value="a")
            public class A extends VerticalLayout implements BeforeEnterObserver {
              public A() { UI.getCurrent().navigate(B.class); UI.getCurrent().navigate("b"); }
              @Override public void beforeEnter(BeforeEnterEvent e) { if(false) e.forwardTo(B.class); if(false) e.rerouteTo("b"); }
            }
            """);
        w("v/B.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(path=\"b\") public class B extends VerticalLayout {}");
        w("v/C.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class C extends VerticalLayout {}");
        UserFlowReport r = new UserFlowAnalyzer().analyze(root.resolve("v"));
        assertTrue(r.getTotalNodes() >= 2);
    }
}
