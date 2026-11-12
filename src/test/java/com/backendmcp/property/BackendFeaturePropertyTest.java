package com.backendmcp.property;

import net.jqwik.api.*;
import org.assertj.core.api.Assertions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property-based tests for BackendFeature record.
 */
class BackendFeaturePropertyTest {

    @Property
    void backendFeature_constructor_shouldPreserveAllFields(@ForAll("validStrings") String name,
                                                             @ForAll("validStrings") String type,
                                                             @ForAll("validStrings") String className,
                                                             @ForAll("validStrings") String description) {
        com.backendmcp.model.BackendFeature feature = new com.backendmcp.model.BackendFeature(name, type, className, description);
        
        assertThat(feature.name()).isEqualTo(name);
        assertThat(feature.type()).isEqualTo(type);
        assertThat(feature.className()).isEqualTo(className);
        assertThat(feature.description()).isEqualTo(description);
    }

    @Property
    void backendFeature_equals_shouldBeReflexive(@ForAll("validStrings") String name,
                                                  @ForAll("validStrings") String type,
                                                  @ForAll("validStrings") String className,
                                                  @ForAll("validStrings") String description) {
        com.backendmcp.model.BackendFeature feature = new com.backendmcp.model.BackendFeature(name, type, className, description);
        
        assertThat(feature).isEqualTo(feature);
    }

    @Property
    void backendFeature_equals_shouldBeSymmetric(@ForAll("validStrings") String name1,
                                                  @ForAll("validStrings") String type1,
                                                  @ForAll("validStrings") String className1,
                                                  @ForAll("validStrings") String description1,
                                                  @ForAll("validStrings") String name2,
                                                  @ForAll("validStrings") String type2,
                                                  @ForAll("validStrings") String className2,
                                                  @ForAll("validStrings") String description2) {
        com.backendmcp.model.BackendFeature feature1 = new com.backendmcp.model.BackendFeature(name1, type1, className1, description1);
        com.backendmcp.model.BackendFeature feature2 = new com.backendmcp.model.BackendFeature(name2, type2, className2, description2);
        
        if (feature1.equals(feature2)) {
            assertThat(feature2.equals(feature1)).isTrue();
        }
    }

    @Property
    void backendFeature_hashCode_shouldBeConsistentWithEquals(@ForAll("validStrings") String name,
                                                                @ForAll("validStrings") String type,
                                                                @ForAll("validStrings") String className,
                                                                @ForAll("validStrings") String description) {
        com.backendmcp.model.BackendFeature feature1 = new com.backendmcp.model.BackendFeature(name, type, className, description);
        com.backendmcp.model.BackendFeature feature2 = new com.backendmcp.model.BackendFeature(name, type, className, description);
        
        assertThat(feature1).isEqualTo(feature2);
        assertThat(feature1.hashCode()).isEqualTo(feature2.hashCode());
    }

    @Provide
    Arbitrary<String> validStrings() {
        return Arbitraries.strings()
            .withCharRange('a', 'z')
            .ofMinLength(1)
            .ofMaxLength(50);
    }
}