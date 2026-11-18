package com.backendmcp.archunit;

import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ArchUnitSecurityRulesTest {

    @Test
    void testClassHasPrivateConstructor() {
        java.lang.reflect.Constructor<?> ctor = ArchUnitSecurityRules.class.getDeclaredConstructors()[0];
        assertTrue(Modifier.isPrivate(ctor.getModifiers()));
    }

    @Test
    void testDefaultPublicEndpointsNotEmpty() {
        assertFalse(ArchUnitSecurityRules.DEFAULT_PUBLIC_ENDPOINTS.isEmpty());
    }

    @Test
    void testDefaultPublicEndpointsContainsHealth() {
        assertTrue(ArchUnitSecurityRules.DEFAULT_PUBLIC_ENDPOINTS.stream()
                .anyMatch(s -> s.contains("health")));
    }

    @Test
    void testControllerMethodsMustHaveSecurityAnnotationRuleExists() {
        ArchRule rule = ArchUnitSecurityRules.controllerMethodsMustHaveSecurityAnnotation();
        assertNotNull(rule);
    }

    @Test
    void testStateChangingEndpointsMustHaveRoleBasedSecurityRuleExists() {
        ArchRule rule = ArchUnitSecurityRules.stateChangingEndpointsMustHaveRoleBasedSecurity();
        assertNotNull(rule);
    }

    @Test
    void testControllersShouldNotHavePermissiveCorsRuleExists() {
        ArchRule rule = ArchUnitSecurityRules.controllersShouldNotHavePermissiveCors();
        assertNotNull(rule);
    }
}
