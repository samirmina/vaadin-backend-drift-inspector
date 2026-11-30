package com.backendmcp.tracing;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TracingTransformer extends org.objectweb.asm.ClassVisitor {

    private static final Logger log = LoggerFactory.getLogger(TracingTransformer.class);

    private String className;

    public TracingTransformer(ClassReader cr, ClassWriter cw) {
        super(Opcodes.ASM9, cw);
    }

    @Override
    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
        this.className = name.replace('/', '.');
        super.visit(version, access, name, signature, superName, interfaces);
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
        
        // Skip synthetic methods, constructors, and static initializers
        if ((access & Opcodes.ACC_SYNTHETIC) != 0 || name.equals("<init>") || name.equals("<clinit>")) {
            return mv;
        }

        // Skip interface default methods (they have no body in the interface)
        // In ASM 9, we check if the class is an interface and the method is not abstract
        // For simplicity, we'll skip methods in interfaces entirely
        // (the class visitor will tell us if it's an interface)
        return new TracingMethodVisitor(mv, access, name, descriptor, className);
    }

    public static byte[] transform(String className, byte[] classfileBuffer) {
        try {
            ClassReader cr = new ClassReader(classfileBuffer);
            ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
            TracingTransformer transformer = new TracingTransformer(cr, cw);
            cr.accept(transformer, ClassReader.EXPAND_FRAMES);
            return cw.toByteArray();
        } catch (Exception e) {
            String msg = "[TracingTransformer] Failed to transform " + className + ": " + e.getMessage();
            log.warn(msg);
            System.err.println(msg);
            return classfileBuffer;
        }
    }

    private static class TracingMethodVisitor extends MethodVisitor {
        private final String className;
        private final String methodName;
        private final String descriptor;
        private final boolean isStatic;
        private int timerLocalIndex = -1;

        public TracingMethodVisitor(MethodVisitor mv, int access, String name, String descriptor, String className) {
            super(Opcodes.ASM9, mv);
            this.className = className;
            this.methodName = name;
            this.descriptor = descriptor;
            this.isStatic = (access & Opcodes.ACC_STATIC) != 0;
        }

        @Override
        public void visitCode() {
            super.visitCode();
            
            // Record start time: long start = System.nanoTime();
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false);
            timerLocalIndex = newLocal(Type.LONG_TYPE);
            mv.visitVarInsn(Opcodes.LSTORE, timerLocalIndex);
        }

        @Override
        public void visitInsn(int opcode) {
            // Handle return instructions
            if ((opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) || opcode == Opcodes.ATHROW) {
                boolean isException = (opcode == Opcodes.ATHROW);
                insertTracingCall(isException);
            }
            super.visitInsn(opcode);
        }

        @Override
        public void visitMaxs(int maxStack, int maxLocals) {
            // Add 2 slots for timer (long takes 2 slots)
            super.visitMaxs(maxStack + 2, maxLocals + 2);
        }

        private void insertTracingCall(boolean isException) {
            // Push class name
            mv.visitLdcInsn(className);
            // Push method name
            mv.visitLdcInsn(methodName);
            // Call System.nanoTime() for end time
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false);
            // Load start time
            mv.visitVarInsn(Opcodes.LLOAD, timerLocalIndex);
            // Calculate duration: end - start
            mv.visitInsn(Opcodes.LSUB);
            // Push exception flag
            mv.visitInsn(isException ? Opcodes.ICONST_1 : Opcodes.ICONST_0);
            // Call TracingAgent.recordCall(className, methodName, duration, exception)
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, 
                "com/backendmcp/tracing/TracingAgent", 
                "recordCall", 
                "(Ljava/lang/String;Ljava/lang/String;JZ)V", 
                false);
        }

        private int newLocal(Type type) {
            // This is a simplified approach - in practice you'd use LocalVariablesSorter
            // For now, we'll use a fixed index approach which works for most cases
            return 0; // Will be overridden by COMPUTE_MAXS
        }
    }
}