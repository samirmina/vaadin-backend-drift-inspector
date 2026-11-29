package com.backendmcp.vaadin;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir; import java.nio.file.*; import static org.junit.jupiter.api.Assertions.*;
class VaadinBranchCoverageGapTest15 {
  @TempDir Path root;
  Path w(String rel,String c)throws Exception{Path p=root.resolve(rel);Files.createDirectories(p.getParent());Files.writeString(p,c);return p;}
  @Test void style() throws Exception {
    w("v/S.java","package v; import com.vaadin.flow.component.button.*; import com.vaadin.flow.component.html.*; import com.vaadin.flow.component.orderedlayout.*; import com.vaadin.flow.component.textfield.*; import com.vaadin.flow.router.Route; @Route(\"s\") public class S extends VerticalLayout { public S(){ Button b=new Button(); b.getStyle().set(\"color\",\"#abc\"); b.getStyle().set(\"color\",\"rgb(0,0,0)\"); b.getStyle().set(\"background\",\"#123456\"); b.getStyle().set(\"background\",\"var(--lumo-base-color)\"); b.getStyle().set(\"border-radius\",\"0px\"); b.getStyle().set(\"border-radius\",\"50%\"); b.getStyle().set(\"padding\",\"0\"); b.getStyle().set(\"margin\",\"10px\"); b.getStyle().set(\"margin\",\"auto\"); b.setWidth(\"100px\"); b.setHeight(\"2em\"); add(b,new Div(),new Span(),new TextField(),new TextArea(),new PasswordField(),new EmailField(),new NumberField(),new IntegerField()); HorizontalLayout hl=new HorizontalLayout(); hl.setWidth(\"10px\"); add(hl); } }");
    assertNotNull(new VaadinStyleAnalyzer().analyze(root.resolve("v")).toSummary());
  }
  @Test void accessibility() throws Exception {
    w("v/A.java","package v; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.component.icon.*; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.component.textfield.*; import com.vaadin.flow.component.checkbox.Checkbox; import com.vaadin.flow.component.combobox.ComboBox; import com.vaadin.flow.component.datepicker.DatePicker; import com.vaadin.flow.component.html.*; import com.vaadin.flow.router.Route; @Route(\"a\") public class A extends VerticalLayout { public A(){ add(new Button(new Icon(VaadinIcon.PLUS))); Button b=new Button(); add(b); Button t=new Button(\"T\"); add(t); Button ar=new Button(); ar.setAriaLabel(\"x\"); add(ar); add(new TextField()); add(new TextField(\"L\")); TextField tf=new TextField(); tf.setAriaLabel(\"a\"); add(tf); add(new PasswordField()); add(new EmailField()); add(new NumberField()); add(new TextArea()); add(new ComboBox<String>()); add(new DatePicker()); add(new Checkbox()); add(new Image()); add(new Image(\"i.png\",\"\")); add(new Image(\"i.png\",\"alt\")); } }");
    assertNotNull(new VaadinAccessibilityAnalyzer().analyze(root.resolve("v")).toSummary());
  }
  @Test void layout() throws Exception {
    w("v/L.java","package v; import com.vaadin.flow.component.button.Button; import com.vaadin.flow.component.icon.Icon; import com.vaadin.flow.component.orderedlayout.*; import com.vaadin.flow.component.html.Div; import com.vaadin.flow.router.Route; @Route(\"l\") public class L extends VerticalLayout { public L(){ HorizontalLayout h=new HorizontalLayout(); h.add(new Button()); h.add(new Icon()); add(h); HorizontalLayout h2=new HorizontalLayout(); h2.setAlignItems(FlexComponent.Alignment.CENTER); h2.add(new Button()); add(h2); VerticalLayout v=new VerticalLayout(); v.setWidthFull(); v.add(new Icon()); add(v); Div d=new Div(); d.add(new Button()); add(d); Button b=new Button(); b.setWidth(\"5px\"); b.setHeight(\"6px\"); add(b); } }");
    assertNotNull(new VaadinLayoutAnalyzer().analyze(root.resolve("v")).toSummary());
    assertNotNull(new VaadinLayoutFixer().fix(root.resolve("v")).toSummary());
  }
  @Test void flow() throws Exception {
    w("v/A.java","package v; import com.vaadin.flow.component.UI; import com.vaadin.flow.component.html.Anchor; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.*; @Route(\"a\") public class A extends VerticalLayout implements BeforeEnterObserver { private RouterLink rl=new RouterLink(\"B\",B.class); public A(){ add(rl,new Anchor(\"/c\",\"c\")); UI.getCurrent().navigate(B.class); UI.navigate(\"b\"); } @Override public void beforeEnter(BeforeEnterEvent e){ e.forwardTo(C.class); } }");
    w("v/B.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"b\") public class B extends VerticalLayout{}");
    w("v/C.java","package v; import com.vaadin.flow.component.orderedlayout.VerticalLayout; import com.vaadin.flow.router.Route; @Route(\"c\") public class C extends VerticalLayout{}");
    assertNotNull(new UserFlowAnalyzer().analyze(root.resolve("v")).toMermaid());
  }
}
