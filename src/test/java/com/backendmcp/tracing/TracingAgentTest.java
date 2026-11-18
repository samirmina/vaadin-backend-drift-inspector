package com.backendmcp.tracing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TracingAgentTest {

    @Test
    void testTracingAgentHasPremainMethod() throws Exception {
        java.lang.reflect.Method premain = TracingAgent.class.getDeclaredMethod("premain", String.class, java.lang.instrument.Instrumentation.class);
        assertNotNull(premain);
    }

    @Test
    void testTracingAgentHasAgentmainMethod() throws Exception {
        java.lang.reflect.Method agentmain = TracingAgent.class.getDeclaredMethod("agentmain", String.class, java.lang.instrument.Instrumentation.class);
        assertNotNull(agentmain);
    }

    @Test
    void testTracingAgentHasEnabledField() throws Exception {
        java.lang.reflect.Field field = TracingAgent.class.getDeclaredField("ENABLED");
        assertNotNull(field);
    }

    @Test
    void testTracingAgentHasTraceCountField() throws Exception {
        java.lang.reflect.Field field = TracingAgent.class.getDeclaredField("TRACE_COUNT");
        assertNotNull(field);
    }

    @Test
    void testTraceEventRecord() {
        TracingAgent.TraceEvent event = new TracingAgent.TraceEvent(
                1000L, "com.example.Service", "method", 500L, "main", true, new String[]{"arg1"}
        );
        assertEquals(1000L, event.timestamp());
        assertEquals("com.example.Service", event.className());
        assertEquals("method", event.methodName());
        assertEquals(500L, event.durationNs());
        assertEquals("main", event.threadName());
        assertTrue(event.isEntry());
        assertArrayEquals(new String[]{"arg1"}, event.args());
    }

    @Test
    void testTraceEventToString() {
        TracingAgent.TraceEvent event = new TracingAgent.TraceEvent(
                1000L, "com.example.Service", "method", 500L, "main", true, new String[]{"arg1"}
        );
        String str = event.toString();
        assertNotNull(str);
        assertTrue(str.contains("com.example.Service"));
    }
}
