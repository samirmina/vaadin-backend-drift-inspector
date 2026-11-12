package com.backendmcp.verification;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DeadMethodTest {

    @Test
    void constructor_createsDeadMethodWithAllFields() {
        DeadMethod deadMethod = new DeadMethod(
            "com.example.MyClass",
            "myMethod",
            "(Ljava/lang/String;)V",
            50
        );

        assertThat(deadMethod.fullClassName()).isEqualTo("com.example.MyClass");
        assertThat(deadMethod.methodName()).isEqualTo("myMethod");
        assertThat(deadMethod.methodDescriptor()).isEqualTo("(Ljava/lang/String;)V");
        assertThat(deadMethod.missedInstructions()).isEqualTo(50);
    }

    @Test
    void toSummary_returnsFormattedString() {
        DeadMethod deadMethod = new DeadMethod(
            "com.example.MyClass",
            "myMethod",
            "(Ljava/lang/String;)V",
            50
        );

        String summary = deadMethod.toSummary();

        assertThat(summary).isEqualTo("com.example.MyClass.myMethod(Ljava/lang/String;)V (missed: 50)");
    }

    @Test
    void toSummary_withZeroMissed_returnsFormattedString() {
        DeadMethod deadMethod = new DeadMethod(
            "com.example.MyClass",
            "myMethod",
            "()V",
            0
        );

        String summary = deadMethod.toSummary();

        assertThat(summary).isEqualTo("com.example.MyClass.myMethod()V (missed: 0)");
    }
}