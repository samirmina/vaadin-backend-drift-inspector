package com.backendmcp.tracing;
import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;
class TracingAgentRecordCallTargetedTest {
  @Test void recordCallPopulatesEvent() {
    AtomicReference<TracingAgent.TraceEvent> ref=new AtomicReference<>();
    TracingAgent.setTraceListener(ref::set);
    long before=System.currentTimeMillis();
    long c=TracingAgent.getTraceCount();
    TracingAgent.recordCall("com.Ex","m", 55L, true);
    TracingAgent.setTraceListener(null);
    TracingAgent.TraceEvent e=ref.get();
    assertNotNull(e);
    assertEquals("com.Ex", e.className());
    assertEquals("m", e.methodName());
    assertEquals(55L, e.durationNs());
    assertTrue(e.isEntry());
    assertNotNull(e.threadName());
    assertNotNull(e.args());
    assertEquals(0, e.args().length);
    assertTrue(e.timestamp() >= before);
    assertEquals(c+1, TracingAgent.getTraceCount());
  }
}
