package com.backendmcp.archunit;

import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.*;

class ArchUnitArchitectureRulesTest {

    @Test
    void testClassHasPrivateConstructor() {
        java.lang.reflect.Constructor<?> ctor = ArchUnitArchitectureRules.class.getDeclaredConstructors()[0];
        assertTrue(Modifier.isPrivate(ctor.getModifiers()));
    }

    @Test
    void testControllerPackageConstant() {
        assertEquals("..controller..", ArchUnitArchitectureRules.CONTROLLER_PACKAGE);
    }

    @Test
    void testServicePackageConstant() {
        assertEquals("..service..", ArchUnitArchitectureRules.SERVICE_PACKAGE);
    }

    @Test
    void testRepositoryPackageConstant() {
        assertNotNull(ArchUnitArchitectureRules.REPOSITORY_PACKAGE);
    }

    @Test
    void testConfigurationClassesInConfigPackageRuleExists() {
        ArchRule rule = ArchUnitArchitectureRules.configurationClassesInConfigPackage();
        assertNotNull(rule);
    }

    @Test
    void testLayeredArchitectureRuleExists() {
        ArchRule rule = ArchUnitArchitectureRules.layeredArchitecture();
        assertNotNull(rule);
    }

    @Test
    void testNoCyclesRuleExists() {
        ArchRule rule = ArchUnitArchitectureRules.noCycles();
        assertNotNull(rule);
    }
}
