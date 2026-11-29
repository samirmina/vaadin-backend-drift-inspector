package com.backendmcp.tracing;
import org.junit.jupiter.api.Test;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;
class TracingAgentAgentmainTargetedTest {
  @Test void agentmainRetransformsTraceableClasses() throws Exception {
    AtomicBoolean retransformed = new AtomicBoolean(false);
    AtomicBoolean added = new AtomicBoolean(false);
    Instrumentation inst = (Instrumentation) Proxy.newProxyInstance(Instrumentation.class.getClassLoader(), new Class<?>[]{Instrumentation.class}, (p,m,a)->{
      if (m.getName().equals("addTransformer")) { added.set(true); return null; }
      if (m.getName().equals("getAllLoadedClasses")) return new Class<?>[]{String.class, TracingAgent.class};
      if (m.getName().equals("retransformClasses")) { retransformed.set(true); return null; }
      if (m.getName().equals("isRetransformClassesSupported")) return true;
      if (m.getReturnType()==boolean.class) return false;
      if (m.getReturnType()==int.class) return 0;
      if (m.getReturnType()==long.class) return 0L;
      return null;
    });
    TracingAgent.setEnabled(true);
    TracingAgent.agentmain("packages=com.backendmcp.tracing.", inst);
    assertTrue(added.get());
    assertTrue(retransformed.get());
    assertSame(inst, TracingAgent.getInstrumentation());
  }
}
