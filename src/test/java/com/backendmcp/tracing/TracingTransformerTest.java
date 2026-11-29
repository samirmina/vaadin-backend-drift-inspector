package com.backendmcp.tracing;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TracingTransformerTest {

    private byte[] simpleClass(String name, boolean withReturn) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        String internal = name.replace('.', '/');
        cw.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, internal, null, "java/lang/Object", null);
        MethodVisitor init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(1, 1);
        init.visitEnd();
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "go", "()I", null, null);
        mv.visitCode();
        mv.visitInsn(Opcodes.ICONST_3);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(1, 1);
        mv.visitEnd();
        MethodVisitor mv2 = cw.visitMethod(Opcodes.ACC_PUBLIC, "boom", "()V", null, null);
        mv2.visitCode();
        mv2.visitTypeInsn(Opcodes.NEW, "java/lang/RuntimeException");
        mv2.visitInsn(Opcodes.DUP);
        mv2.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/RuntimeException", "<init>", "()V", false);
        mv2.visitInsn(Opcodes.ATHROW);
        mv2.visitMaxs(2, 1);
        mv2.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    @Test
    void transformProducesBytecode() {
        byte[] original = simpleClass("com.example.Sample", true);
        byte[] transformed = TracingTransformer.transform("com.example.Sample", original);
        assertNotNull(transformed);
        assertTrue(transformed.length > 0);
        // transformed should be loadable as class bytes structure
        ClassReader cr = new ClassReader(transformed);
        assertEquals("com/example/Sample", cr.getClassName());
    }

    @Test
    void transformHandlesBadBytes() {
        byte[] bad = new byte[]{1,2,3};
        byte[] out = TracingTransformer.transform("Bad", bad);
        assertArrayEquals(bad, out);
    }

    @Test
    void tracingAgentTransformerSkipsWhenDisabledOrNotMatching() throws Exception {
        TracingAgent.setEnabled(false);
        TracingAgent.setTraceListener(null);
        TracingAgent.premain("packages=com.example.", noopInstrumentation());
        TracingAgent.setEnabled(false);
        ClassFileTransformer t = new TracingAgent.TracingAgentTransformer();
        byte[] original = simpleClass("com.other.Sample", true);
        byte[] out = t.transform(null, null, "com/other/Sample", null, null, original);
        assertNull(out);
        TracingAgent.setEnabled(true);
        byte[] out2 = t.transform(null, null, "com/other/Sample", null, null, original);
        assertNull(out2);
        TracingAgent.setEnabled(true);
    }

    @Test
    void tracingAgentTransformerTransformsMatchingClass() throws Exception {
        TracingAgent.premain("packages=com/example/", noopInstrumentation());
        TracingAgent.setEnabled(true);
        ClassFileTransformer t = new TracingAgent.TracingAgentTransformer();
        byte[] original = simpleClass("com.example.Sample", true);
        byte[] out = t.transform(null, null, "com/example/Sample", null, null, original);
        assertNotNull(out);
        assertTrue(out.length > 0);
    }

    @Test
    void transformedClassCanRunAndRecordsTrace() throws Exception {
        TracingAgent.premain("packages=com.example.trace.", noopInstrumentation());
        TracingAgent.setEnabled(true);
        long before = TracingAgent.getTraceCount();
        java.util.concurrent.atomic.AtomicReference<TracingAgent.TraceEvent> ref = new java.util.concurrent.atomic.AtomicReference<>();
        TracingAgent.setTraceListener(ref::set);
        try {
            byte[] original = simpleClass("com.example.trace.Sample", true);
            byte[] out = TracingTransformer.transform("com.example.trace.Sample", original);
            assertNotNull(out);
            Class<?> cls = new ByteArrayClassLoader().define("com.example.trace.Sample", out);
            Object inst = cls.getDeclaredConstructor().newInstance();
            Object v = cls.getMethod("go").invoke(inst);
            assertEquals(3, v);
            assertTrue(TracingAgent.getTraceCount() > before);
            TracingAgent.TraceEvent ev = ref.get();
            assertNotNull(ev);
            assertEquals("com.example.trace.Sample", ev.className());
            assertEquals("go", ev.methodName());
            assertTrue(ev.durationNs() >= 0);
        } finally {
            TracingAgent.setTraceListener(null);
        }
    }

    @Test
    void transformedThrowingMethodRecordsTrace() throws Exception {
        TracingAgent.premain("packages=com.example.throwing.", noopInstrumentation());
        TracingAgent.setEnabled(true);
        long before = TracingAgent.getTraceCount();
        java.util.concurrent.atomic.AtomicReference<TracingAgent.TraceEvent> ref = new java.util.concurrent.atomic.AtomicReference<>();
        TracingAgent.setTraceListener(ref::set);
        try {
            byte[] original = simpleClass("com.example.throwing.Sample", true);
            byte[] out = TracingTransformer.transform("com.example.throwing.Sample", original);
            Class<?> cls = new ByteArrayClassLoader().define("com.example.throwing.Sample", out);
            Object inst = cls.getDeclaredConstructor().newInstance();
            assertThrows(java.lang.reflect.InvocationTargetException.class, () -> cls.getMethod("boom").invoke(inst));
            assertTrue(TracingAgent.getTraceCount() > before);
            assertNotNull(ref.get());
        } finally {
            TracingAgent.setTraceListener(null);
        }
    }

    static class ByteArrayClassLoader extends ClassLoader {
        Class<?> define(String name, byte[] bytes) {
            return defineClass(name, bytes, 0, bytes.length);
        }
    }

    private Instrumentation noopInstrumentation() {
        return (Instrumentation) Proxy.newProxyInstance(
                Instrumentation.class.getClassLoader(),
                new Class<?>[]{Instrumentation.class},
                (proxy, method, args) -> {
                    Class<?> rt = method.getReturnType();
                    if (rt == boolean.class) return false;
                    if (rt == int.class) return 0;
                    if (rt == long.class) return 0L;
                    if (rt == void.class) return null;
                    if (rt.isArray()) return java.lang.reflect.Array.newInstance(rt.getComponentType(), 0);
                    return null;
                });
    }
}
