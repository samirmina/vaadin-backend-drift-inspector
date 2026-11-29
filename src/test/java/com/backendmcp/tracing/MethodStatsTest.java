package com.backendmcp.tracing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MethodStatsTest {

    @Test
    void recordsCallsAndComputesStats() {
        MethodStats s = new MethodStats("C", "m");
        assertEquals("C", s.getClassName());
        assertEquals("m", s.getMethodName());
        assertEquals(0, s.getCallCount());
        assertEquals(0, s.getMinDurationNanos());
        assertEquals(0, s.getMaxDurationNanos());
        assertEquals(0.0, s.getAvgDurationNanos());
        assertNull(s.getFirstCall());
        assertNull(s.getLastCall());

        s.recordCall(100, false);
        s.recordCall(300, true);
        assertEquals(2, s.getCallCount());
        assertEquals(400, s.getTotalDurationNanos());
        assertEquals(100, s.getMinDurationNanos());
        assertEquals(300, s.getMaxDurationNanos());
        assertEquals(200.0, s.getAvgDurationNanos());
        assertEquals(1, s.getExceptionCount());
        assertNotNull(s.getFirstCall());
        assertNotNull(s.getLastCall());
    }

    @Test
    void toJsonEscapesAndContainsFields() {
        MethodStats s = new MethodStats("com.Ex\"ample", "m\n");
        s.recordCall(10, false);
        String json = s.toJson();
        assertTrue(json.startsWith("{"));
        assertTrue(json.endsWith("}"));
        assertTrue(json.contains("\"class\":\"com.Ex\\\"ample\""));
        assertTrue(json.contains("\"method\":\"m\\n\""));
        assertTrue(json.contains("\"callCount\":1"));
        assertTrue(json.contains("\"totalDurationNanos\":10"));
        assertTrue(json.contains("\"minDurationNanos\":10"));
        assertTrue(json.contains("\"maxDurationNanos\":10"));
        assertTrue(json.contains("\"avgDurationNanos\":10.00"));
        assertTrue(json.contains("\"exceptionCount\":0"));
        assertTrue(json.contains("\"firstCall\":\""));
        assertTrue(json.contains("\"lastCall\":\""));
        assertFalse(json.contains("com.Ex\"ample"));

        MethodStats fresh = new MethodStats("A", "b");
        String empty = fresh.toJson();
        assertTrue(empty.contains("\"callCount\":0"));
        assertTrue(empty.contains("\"minDurationNanos\":0"));
        assertTrue(empty.contains("\"maxDurationNanos\":0"));
        assertTrue(empty.contains("\"avgDurationNanos\":0.00"));
        assertTrue(empty.contains("\"exceptionCount\":0"));
        assertTrue(empty.contains("\"firstCall\":\"\""));
        assertTrue(empty.contains("\"lastCall\":\"\""));
    }
}
