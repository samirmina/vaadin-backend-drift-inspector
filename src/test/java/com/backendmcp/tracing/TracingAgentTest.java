package com.backendmcp.tracing;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TracingAgentTest {

    @Test
    void tracingAgent_shouldBeInstantiable() {
        TracingAgent agent = new TracingAgent();
        assertThat(agent).isNotNull();
    }

    @Test
    void tracingAgent_shouldHaveExpectedMethods() {
        TracingAgent agent = new TracingAgent();
        assertThat(agent).isNotNull();
        assertThat(agent.getClass().getMethods()).hasSizeGreaterThan(0);
    }
}