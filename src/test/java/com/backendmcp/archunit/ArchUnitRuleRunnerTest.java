package com.backendmcp.archunit;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.junit.jupiter.api.Assertions.*;

class ArchUnitRuleRunnerTest {

    @Test
    void checkRulesAndViolations() {
        JavaClasses imported = new ClassFileImporter().importPackages("com.backendmcp.archunit");
        ArchRule rule = classes().that().haveSimpleNameEndingWith("RuleRunner").should().bePublic();
        Map<String, List<String>> results = ArchUnitRuleRunner.checkRules(imported, Map.of("r1", rule));
        assertNotNull(results.get("r1"));
        assertTrue(results.get("r1").isEmpty());
        assertFalse(ArchUnitRuleRunner.hasViolations(results));
        assertFalse(ArchUnitRuleRunner.hasViolations(Map.of("ok", List.of())));
        assertFalse(ArchUnitRuleRunner.hasViolations(Map.of("ok", List.of(), "ok2", List.of())));
        assertTrue(ArchUnitRuleRunner.hasViolations(Map.of("bad", List.of("v"))));
        assertTrue(ArchUnitRuleRunner.hasViolations(Map.of("ok", List.of(), "bad", List.of("v"))));
        assertEquals(0, ArchUnitRuleRunner.totalViolations(Map.of("ok", List.of())));
        assertEquals(2, ArchUnitRuleRunner.totalViolations(Map.of("a", List.of("1","2"))));
        assertEquals(1, ArchUnitRuleRunner.totalViolations(Map.of("ok", List.of(), "a", List.of("1"))));
    }

    @Test
    void checkRuleReturnsViolations() {
        JavaClasses imported = new ClassFileImporter().importPackages("com.backendmcp.archunit");
        ArchRule failing = classes().that().haveSimpleNameEndingWith("RuleRunner").should().beInterfaces();
        List<String> v = ArchUnitRuleRunner.checkRule(imported, failing, "failing");
        assertFalse(v.isEmpty());
    }

    @Test
    void importClassesHandlesMissingTarget() {
        JavaClasses classes = ArchUnitRuleRunner.importClasses(Path.of("/tmp/nonexistent-project"));
        assertNotNull(classes);
    }
}
