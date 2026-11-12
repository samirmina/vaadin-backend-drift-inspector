package com.backendmcp.verification;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DeadLineTest {

    @Test
    void constructor_createsDeadLineWithAllFields() {
        DeadLine deadLine = new DeadLine(
            "com.example.MyClass",
            42
        );

        assertThat(deadLine.fullClassName()).isEqualTo("com.example.MyClass");
        assertThat(deadLine.lineNumber()).isEqualTo(42);
    }

    @Test
    void toSummary_returnsFormattedString() {
        DeadLine deadLine = new DeadLine(
            "com.example.MyClass",
            42
        );

        String summary = deadLine.toSummary();

        assertThat(summary).isEqualTo("com.example.MyClass:42");
    }

    @Test
    void toSummary_withDifferentLineNumber_returnsFormattedString() {
        DeadLine deadLine = new DeadLine(
            "com.example.AnotherClass",
            100
        );

        String summary = deadLine.toSummary();

        assertThat(summary).isEqualTo("com.example.AnotherClass:100");
    }
}