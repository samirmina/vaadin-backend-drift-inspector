package com.backendmcp.archunit;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.*;

class ArchUnitRuleRunnerTest {

    @Test
    void testClassHasPrivateConstructor() {
        java.lang.reflect.Constructor<?> ctor = ArchUnitRuleRunner.class.getDeclaredConstructors()[0];
        assertTrue(Modifier.isPrivate(ctor.getModifiers()));
    }

    @Test
    void testCheckRuleMethodExists() throws Exception {
        java.lang.reflect.Method method = ArchUnitRuleRunner.class.getDeclaredMethod(
                "checkRule",
                com.tngtech.archunit.core.domain.JavaClasses.class,
                com.tngtech.archunit.lang.ArchRule.class,
                String.class
        );
        assertNotNull(method);
    }

    @Test
    void testImportClassesMethodExists() throws Exception {
        java.lang.reflect.Method method = ArchUnitRuleRunner.class.getDeclaredMethod(
                "importClasses",
                java.nio.file.Path.class
        );
        assertNotNull(method);
    }
}
