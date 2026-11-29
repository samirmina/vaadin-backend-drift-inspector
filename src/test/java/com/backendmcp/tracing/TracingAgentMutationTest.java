package com.backendmcp.tracing;

import org.junit.jupiter.api.Test;
import java.lang.instrument.Instrumentation;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TracingAgentMutationTest {

    @Test
    void premainHandlesNullInstrumentation() {
        assertThrows(NullPointerException.class, () -> TracingAgent.premain("", null));
    }

    @Test
    void premainHandlesAgentArgs() {
        assertThrows(NullPointerException.class, () -> TracingAgent.premain("output=trace.jsonl", null));
    }

    @Test
    void agentmainHandlesNullInstrumentation() {
        assertThrows(NullPointerException.class, () -> TracingAgent.agentmain("", null));
    }

    @Test
    void agentmainHandlesAgentArgs() {
        assertThrows(NullPointerException.class, () -> TracingAgent.agentmain("x=y", null));
    }

    @Test
    void recordCallIncrementsAndNotifiesListener() {
        long[] observed = new long[2];
        AtomicBoolean called = new AtomicBoolean(false);
        TracingAgent.setTraceListener(event -> {
            called.set(true);
            observed[0] = event.durationNs();
            observed[1] = event.isEntry() ? 1 : 0;
        });
        TracingAgent.recordCall("C", "m", 123L, true);
        assertTrue(called.get());
        assertEquals(123L, observed[0]);
        assertEquals(1L, observed[1]);
        assertTrue(TracingAgent.getTraceCount() >= 1);
        TracingAgent.setTraceListener(null);
    }

    @Test
    void premainRegistersTransformerAndSetsInstrumentation() {
        Instrumentation inst = mock(Instrumentation.class);
        TracingAgent.setEnabled(true);
        TracingAgent.premain(null, inst);
        assertTrue(TracingAgent.isEnabled());
        verify(inst).addTransformer(any(), eq(true));
        assertSame(inst, TracingAgent.getInstrumentation());
    }

    @Test
    void agentmainRegistersTransformerAndRetransforms() throws Exception {
        TracingAgent.setEnabled(true);
        Instrumentation inst = mock(Instrumentation.class);
        when(inst.isRetransformClassesSupported()).thenReturn(true);
        when(inst.getAllLoadedClasses()).thenReturn(new Class<?>[0]);
        TracingAgent.agentmain("", inst);
        assertTrue(TracingAgent.isEnabled());
        verify(inst).addTransformer(any(), eq(true));
        verify(inst).getAllLoadedClasses();
    }

    @Test
    void setEnabledToggles() {
        TracingAgent.setEnabled(true);
        assertTrue(TracingAgent.isEnabled());
        TracingAgent.setEnabled(false);
        assertFalse(TracingAgent.isEnabled());
        TracingAgent.setEnabled(true);
    }

    @Test
    void recordCallIncrementsCount() {
        TracingAgent.setTraceListener(null);
        long before = TracingAgent.getTraceCount();
        TracingAgent.recordCall("A", "b", 1L, false);
        assertEquals(before + 1, TracingAgent.getTraceCount());
    }
}
