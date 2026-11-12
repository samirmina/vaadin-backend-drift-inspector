package com.backendmcp.tracing;

import java.lang.instrument.Instrumentation;
import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

/**
 * Tracing agent entry point for the shaded JAR.
 * This is the main class specified in the agent JAR manifest.
 */
public class TracingAgentMain {

    /**
     * Premain entry point for static agent attachment.
     */
    public static void premain(String agentArgs, Instrumentation inst) {
        TracingAgent.premain(agentArgs, inst);
    }

    /**
     * Agentmain entry point for dynamic agent attachment.
     */
    public static void agentmain(String agentArgs, Instrumentation inst) {
        TracingAgent.agentmain(agentArgs, inst);
    }
}