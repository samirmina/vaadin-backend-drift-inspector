package com.backendmcp.mcp;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Method;
import static org.junit.jupiter.api.Assertions.*;
class InfrastructureConsolidatedConfigToJsonTargetedTest {
    static class Bad { public Bad self = this; }
    @Test
    void toJsonSerializesAndHandlesError() throws Exception {
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        Method m = InfrastructureConsolidatedConfig.class.getDeclaredMethod("toJson", Object.class);
        m.setAccessible(true);
        String ok = (String) m.invoke(cfg, java.util.Map.of("a", 1));
        assertTrue(ok.contains("\"a\""));
        assertTrue(ok.contains("1"));
        String err = (String) m.invoke(cfg, new Bad());
        assertTrue(err.contains("error"));
    }
}
