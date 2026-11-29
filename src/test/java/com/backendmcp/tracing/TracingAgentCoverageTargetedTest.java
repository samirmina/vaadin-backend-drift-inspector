package com.backendmcp.tracing;
import org.junit.jupiter.api.Test;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;
class TracingAgentCoverageTargetedTest {
  @Test void premainAndAgentmainWithMockInstrumentation() throws Exception {
    AtomicBoolean add= new AtomicBoolean(false);
    Instrumentation inst=(Instrumentation) Proxy.newProxyInstance(Instrumentation.class.getClassLoader(), new Class<?>[]{Instrumentation.class}, (p,m,a)->{
      if(m.getName().equals("addTransformer")) { add.set(true); return null; }
      if(m.getName().equals("getAllLoadedClasses")) return new Class<?>[0];
      if(m.getName().equals("retransformClasses")) return null;
      if(m.getName().equals("isRetransformClassesSupported")) return true;
      if(m.getReturnType()==boolean.class) return false;
      if(m.getReturnType()==int.class) return 0;
      if(m.getReturnType()==long.class) return 0L;
      return null;
    });
    TracingAgent.premain("packages=com.backendmcp.;disable", inst);
    assertNotNull(TracingAgent.getInstrumentation());
    TracingAgent.setEnabled(true);
    assertTrue(TracingAgent.isEnabled());
    TracingAgent.agentmain("packages=com.backendmcp.test.", inst);
    assertTrue(add.get());
    assertFalse(TracingAgent.shouldTrace("java.lang.String"));
  }
  @Test void shouldTraceDisabled() {
    TracingAgent.setEnabled(false);
    assertFalse(TracingAgent.shouldTrace("com.backendmcp.Foo"));
    TracingAgent.setEnabled(true);
  }
}
