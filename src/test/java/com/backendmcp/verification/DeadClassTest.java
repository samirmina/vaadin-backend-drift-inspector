package com.backendmcp.verification;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DeadClassTest {

    @Test
    void constructor_createsDeadClassWithAllFields() {
        DeadClass deadClass = new DeadClass(
            "com.example.MyClass",
            "com.example",
            "MyClass",
            100,
            0
        );

        assertThat(deadClass.fullClassName()).isEqualTo("com.example.MyClass");
        assertThat(deadClass.packageName()).isEqualTo("com.example");
        assertThat(deadClass.simpleName()).isEqualTo("MyClass");
        assertThat(deadClass.missedInstructions()).isEqualTo(100);
        assertThat(deadClass.coveredInstructions()).isEqualTo(0);
    }

    @Test
    void toSummary_returnsFormattedString() {
        DeadClass deadClass = new DeadClass(
            "com.example.MyClass",
            "com.example",
            "MyClass",
            100,
            0
        );

        String summary = deadClass.toSummary();

        assertThat(summary).isEqualTo("com.example.MyClass (missed: 100, covered: 0)");
    }

    @Test
    void toSummary_withCoveredInstructions_returnsFormattedString() {
        DeadClass deadClass = new DeadClass(
            "com.example.MyClass",
            "com.example",
            "MyClass",
            50,
            25
        );

        String summary = deadClass.toSummary();

        assertThat(summary).isEqualTo("com.example.MyClass (missed: 50, covered: 25)");
    }
}