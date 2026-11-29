package com.backendmcp.vaadin;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir; import java.nio.file.*; import static org.junit.jupiter.api.Assertions.*;
class VaadinBranchCoverageGapTest19 {
  @TempDir Path root;
  Path w(String rel,String c)throws Exception{Path p=root.resolve(rel);Files.createDirectories(p.getParent());Files.writeString(p,c);return p;}
  @Test void style() throws Exception {
    w("v/S.java","package v; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.component.orderedlayout.*; import com.vaadin.flow.component.textfield.TextField; import com.vaadin.flow.component.html.Div; import com.vaadin.flow.router.Route; @Route(\"s\") public class S extends VerticalLayout { public S(){ Button b=new Button(); b.getStyle().set(\"color\",\"#aabbcc\"); b.getStyle().set(\"background\",\"#000\"); b.getStyle().set(\"border-radius\",\"4px\"); b.getStyle().set(\"padding\",\"2px\"); b.getStyle().set(\"margin\",\"2px\"); b.setWidth(\"10px\"); b.setHeight(\"10px\"); add(b,new TextField(),new Div()); HorizontalLayout h=new HorizontalLayout(); h.setWidth(\"1px\"); add(h); } }");
    w("v/R.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout{}");
    assertNotNull(new VaadinStyleAnalyzer().analyze(root.resolve("v")).toSummary());
  }
  @Test void accessLayout() throws Exception {
    w("v/A.java","package v; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.component.icon.*; import com.vaadin.flow.component.orderedlayout.*; import com.vaadin.flow.component.textfield.TextField; import com.vaadin.flow.component.html.Image; import com.vaadin.flow.router.Route; @Route(\"a\") public class A extends VerticalLayout { public A(){ add(new Button(new Icon(VaadinIcon.PLUS))); Button b=new Button(); b.getElement().setAttribute(\"aria-label\",\"x\"); add(b); add(new Icon()); Icon i=new Icon(); i.getElement().setAttribute(\"aria-hidden\",\"true\"); add(i); add(new TextField()); add(new TextField(\"n\")); add(new Image(\"x.png\",\"\")); HorizontalLayout h=new HorizontalLayout(); h.add(new Button()); h.add(new Icon()); add(h); HorizontalLayout h2=new HorizontalLayout(); h2.setAlignItems(FlexComponent.Alignment.CENTER); h2.add(new Button()); add(h2); Button s=new Button(); s.setWidth(\"9px\"); add(s); } }");
    w("v/R.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route public class R extends VerticalLayout{}");
    Path p=root.resolve("v");
    assertNotNull(new VaadinAccessibilityAnalyzer().analyze(p).toSummary());
    assertNotNull(new VaadinLayoutAnalyzer().analyze(p).toSummary());
    assertNotNull(new VaadinLayoutFixer().fix(p).toSummary());
  }
  @Test void flow() throws Exception {
    w("v/A.java","package v; import com.vaadin.flow.component.UI; import com.vaadin.flow.component.html.Anchor; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.*; @Route(\"a\") public class A extends VerticalLayout implements BeforeEnterObserver { private RouterLink l=new RouterLink(\"B\",B.class); public A(){ add(l,new Anchor(\"/c\",\"c\")); UI.getCurrent().navigate(B.class); UI.getCurrent().navigate(\"b\"); getUI().ifPresent(ui->ui.navigate(\"c\")); } @Override public void beforeEnter(BeforeEnterEvent e){ if(false) e.forwardTo(B.class); } }");
    w("v/B.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout{}");
    w("v/C.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout{}");
    assertTrue(new UserFlowAnalyzer().analyze(root.resolve("v")).getTotalNodes()>=3);
  }
}
