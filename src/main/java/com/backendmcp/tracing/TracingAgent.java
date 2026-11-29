package com.backendmcp.tracing;

import java.lang.instrument.Instrumentation;
import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.lang.instrument.ClassDefinition;
import java.lang.instrument.UnmodifiableClassException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Java Agent for runtime tracing and performance monitoring.
 * Can be attached at JVM startup (-javaagent:tracing-agent.jar) or dynamically.
 */
public class TracingAgent {

    private static final Logger log = LoggerFactory.getLogger(TracingAgent.class);

    private static final Set<String> TRACED_PACKAGES = ConcurrentHashMap.newKeySet();
    private static final AtomicLong TRACE_COUNT = new AtomicLong(0);
    private static volatile Consumer<TraceEvent> TRACE_LISTENER = null;
    private static Instrumentation INSTRUMENTATION = null;
    private static volatile boolean ENABLED = true;

    /**
     * Agent entry point - called when agent is loaded at startup.
     */
    public static void premain(String agentArgs, Instrumentation inst) {
        INSTRUMENTATION = inst;
        parseAgentArgs(agentArgs);
        
        // Add transformer for class instrumentation
        inst.addTransformer(new TracingAgentTransformer(), true);
        
        log.info("[TracingAgent] Initialized with packages: {}", TRACED_PACKAGES);
    }

    /**
     * Agent entry point - called when agent is attached dynamically.
     */
    public static void agentmain(String agentArgs, Instrumentation inst) {
        INSTRUMENTATION = inst;
        parseAgentArgs(agentArgs);
        
        // Add transformer for class instrumentation
        inst.addTransformer(new TracingAgentTransformer(), true);
        
        // Retransform already loaded classes
        try {
            Class<?>[] loadedClasses = inst.getAllLoadedClasses();
            for (Class<?> clazz : loadedClasses) {
                if (shouldTrace(clazz.getName())) {
                    inst.retransformClasses(clazz);
                }
            }
        } catch (UnmodifiableClassException e) {
            log.warn("[TracingAgent] Failed to retransform classes: {}", e.getMessage());
        }
        
        log.info("[TracingAgent] Dynamically attached with packages: {}", TRACED_PACKAGES);
    }

    private static void parseAgentArgs(String agentArgs) {
        if (agentArgs == null || agentArgs.isEmpty()) {
            // Default to tracing all com.backendmcp packages
            TRACED_PACKAGES.add("com.backendmcp.");
            return;
        }
        
        String[] args = agentArgs.split(",");
        for (String arg : args) {
            String trimmed = arg.trim();
            if (trimmed.startsWith("packages=")) {
                String packages = trimmed.substring("packages=".length());
                for (String pkg : packages.split(";")) {
                    TRACED_PACKAGES.add(pkg.trim());
                }
            } else if (trimmed.equals("disable")) {
                ENABLED = false;
            }
        }
        
        if (TRACED_PACKAGES.isEmpty()) {
            TRACED_PACKAGES.add("com.backendmcp.");
        }
    }

    /**
     * Check if a class should be traced based on its package.
     * Package-private for access by TracingAgentTransformer.
     */
    static boolean shouldTrace(String className) {
        if (!ENABLED) return false;
        return TRACED_PACKAGES.stream().anyMatch(className::startsWith);
    }

    /**
     * Set a custom trace listener for receiving trace events.
     */
    public static void setTraceListener(Consumer<TraceEvent> listener) {
        TRACE_LISTENER = listener;
    }

    /**
     * Get the instrumentation instance.
     */
    public static Instrumentation getInstrumentation() {
        return INSTRUMENTATION;
    }

    /**
     * Check if tracing is enabled.
     */
    public static boolean isEnabled() {
        return ENABLED;
    }

    /**
     * Enable or disable tracing.
     */
    public static void setEnabled(boolean enabled) {
        ENABLED = enabled;
    }

    /**
     * Get trace count.
     */
    public static long getTraceCount() {
        return TRACE_COUNT.get();
    }

    /**
     * Record a method call from instrumented bytecode.
     */
    public static void recordCall(String className, String methodName, long durationNanos, boolean exception) {
        long count = TRACE_COUNT.incrementAndGet();
        Consumer<TraceEvent> listener = TRACE_LISTENER;
        if (listener != null) {
            listener.accept(new TraceEvent(System.currentTimeMillis(), className, methodName, durationNanos, Thread.currentThread().getName(), true, new String[0]));
        }
    }

    /**
     * Trace event record.
     */
    public record TraceEvent(
        long timestamp,
        String className,
        String methodName,
        long durationNs,
        String threadName,
        boolean isEntry,
        String[] args
    ) {}

    /**
     * Wrapper ClassFileTransformer that uses ASM-based TracingTransformer internally.
     * This implements the ClassFileTransformer interface required by the instrumentation API.
     */
    static class TracingAgentTransformer implements ClassFileTransformer {

        @Override
        public byte[] transform(Module module, ClassLoader loader, String className, 
                                Class<?> classBeingRedefined, ProtectionDomain protectionDomain,
                                byte[] classfileBuffer) {
            
            if (!ENABLED || !shouldTrace(className)) {
                return null;
            }
            
            try {
                // Use the ASM-based transformer
                return TracingTransformer.transform(className, classfileBuffer);
            } catch (Exception e) {
                log.warn("[TracingAgent] Failed to transform {}: {}", className, e.getMessage());
                return null;
            }
        }
    }
}