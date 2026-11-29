package com.backendmcp.tracing;
import org.junit.jupiter.api.Test;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;
class TracingAgentPremainTargetedTest {
  @Test void premainRegistersTransformerAndRespectsDisableArg() {
    AtomicBoolean added = new AtomicBoolean(false);
    Instrumentation inst = (Instrumentation) Proxy.newProxyInstance(Instrumentation.class.getClassLoader(), new Class<?>[]{Instrumentation.class}, (p,m,a)->{
      if (m.getName().equals("addTransformer")) { added.set(true); return null; }
      if (m.getName().equals("isRetransformClassesSupported")) return true;
      if (m.getReturnType()==boolean.class) return false;
      if (m.getReturnType()==int.class) return 0;
      if (m.getReturnType()==long.class) return 0L;
      return null;
    });
    TracingAgent.setEnabled(true);
    TracingAgent.premain("disable,packages=com.example.", inst);
    assertTrue(added.get());
    assertSame(inst, TracingAgent.getInstrumentation());
    assertFalse(TracingAgent.isEnabled());
    TracingAgent.setEnabled(true);
  }
}
