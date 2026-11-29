package com.backendmcp.tracing;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import static org.junit.jupiter.api.Assertions.*;
class TracingTransformerSurvivorTest {
  static byte[] sampleClass() {
    ClassWriter cw=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);
    cw.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "com/example/S", null, "java/lang/Object", null);
    MethodVisitor init=cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
    init.visitCode(); init.visitVarInsn(Opcodes.ALOAD,0); init.visitMethodInsn(Opcodes.INVOKESPECIAL,"java/lang/Object","<init>","()V",false); init.visitInsn(Opcodes.RETURN); init.visitMaxs(1,1); init.visitEnd();
    MethodVisitor m=cw.visitMethod(Opcodes.ACC_PUBLIC,"go","()I",null,null);
    m.visitCode(); m.visitInsn(Opcodes.ICONST_1); m.visitInsn(Opcodes.IRETURN); m.visitMaxs(1,1); m.visitEnd();
    MethodVisitor t=cw.visitMethod(Opcodes.ACC_PUBLIC,"th","()V",null,null);
    t.visitCode(); t.visitTypeInsn(Opcodes.NEW,"java/lang/RuntimeException"); t.visitInsn(Opcodes.DUP); t.visitMethodInsn(Opcodes.INVOKESPECIAL,"java/lang/RuntimeException","<init>","()V",false); t.visitInsn(Opcodes.ATHROW); t.visitMaxs(2,1); t.visitEnd();
    cw.visitEnd(); return cw.toByteArray();
  }
  @Test void transformProducesValidBytes() {
    byte[] in=sampleClass();
    byte[] out=TracingTransformer.transform("com.example.S", in);
    assertNotNull(out); assertTrue(out.length>0);
    ClassReader cr=new ClassReader(out);
    ClassWriter cw=new ClassWriter(0);
    cr.accept(cw,0);
    assertTrue(cw.toByteArray().length>0);
  }
  @Test void transformBadBytesReturnsOriginal() {
    byte[] bad=new byte[]{1,2,3};
    java.io.PrintStream old = System.err;
    java.io.ByteArrayOutputStream err = new java.io.ByteArrayOutputStream();
    System.setErr(new java.io.PrintStream(err));
    try {
      byte[] out=TracingTransformer.transform("BadClassName", bad);
      assertSame(bad, out);
      String msg = err.toString(java.nio.charset.StandardCharsets.UTF_8);
      assertTrue(msg.contains("[TracingTransformer] Failed to transform BadClassName"), msg);
    } finally {
      System.setErr(old);
    }
  }
}
