package com.backendmcp.tracing;

import org.junit.jupiter.api.Test;
import java.lang.instrument.Instrumentation;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TracingAgentMainTest {
    @Test
    void premainDelegates() {
        Instrumentation inst = mock(Instrumentation.class);
        TracingAgentMain.premain("", inst);
        verify(inst).addTransformer(any(), eq(true));
    }

    @Test
    void agentmainDelegates() {
        Instrumentation inst = mock(Instrumentation.class);
        when(inst.getAllLoadedClasses()).thenReturn(new Class<?>[0]);
        TracingAgentMain.agentmain("", inst);
        verify(inst).addTransformer(any(), eq(true));
    }
}
