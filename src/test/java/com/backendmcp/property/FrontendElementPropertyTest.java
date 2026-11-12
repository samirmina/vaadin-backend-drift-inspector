package com.backendmcp.property;

import net.jqwik.api.*;
import org.assertj.core.api.Assertions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property-based tests for FrontendElement record.
 */
class FrontendElementPropertyTest {

    @Property
    void frontendElement_constructor_shouldPreserveAllFields(@ForAll("validStrings") String name,
                                                              @ForAll("validStrings") String type,
                                                              @ForAll("validStrings") String className,
                                                              @ForAll("validStrings") String description) {
        com.backendmcp.model.FrontendElement element = new com.backendmcp.model.FrontendElement(name, type, className, description);
        
        assertThat(element.name()).isEqualTo(name);
        assertThat(element.type()).isEqualTo(type);
        assertThat(element.className()).isEqualTo(className);
        assertThat(element.description()).isEqualTo(description);
    }

    @Property
    void frontendElement_equals_shouldBeReflexive(@ForAll("validStrings") String name,
                                                   @ForAll("validStrings") String type,
                                                   @ForAll("validStrings") String className,
                                                   @ForAll("validStrings") String description) {
        com.backendmcp.model.FrontendElement element = new com.backendmcp.model.FrontendElement(name, type, className, description);
        
        assertThat(element).isEqualTo(element);
    }

    @Property
    void frontendElement_hashCode_shouldBeConsistentWithEquals(@ForAll("validStrings") String name,
                                                                 @ForAll("validStrings") String type,
                                                                 @ForAll("validStrings") String className,
                                                                 @ForAll("validStrings") String description) {
        com.backendmcp.model.FrontendElement element1 = new com.backendmcp.model.FrontendElement(name, type, className, description);
        com.backendmcp.model.FrontendElement element2 = new com.backendmcp.model.FrontendElement(name, type, className, description);
        
        assertThat(element1).isEqualTo(element2);
        assertThat(element1.hashCode()).isEqualTo(element2.hashCode());
    }

    @Provide
    Arbitrary<String> validStrings() {
        return Arbitraries.strings()
            .withCharRange('a', 'z')
            .ofMinLength(1)
            .ofMaxLength(50);
    }
}