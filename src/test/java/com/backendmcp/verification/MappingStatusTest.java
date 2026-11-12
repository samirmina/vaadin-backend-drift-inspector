package com.backendmcp.verification;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MappingStatusTest {

    @Test
    void allStatuses_areAccessible() {
        assertThat(MappingStatus.MATCHED).isNotNull();
        assertThat(MappingStatus.MISSING_VIEW).isNotNull();
        assertThat(MappingStatus.MISSING_ENDPOINT).isNotNull();
        assertThat(MappingStatus.API_ONLY).isNotNull();
        assertThat(MappingStatus.STATIC_VIEW).isNotNull();
    }

    @Test
    void values_containsAllStatuses() {
        MappingStatus[] values = MappingStatus.values();

        assertThat(values).hasSize(5);
        assertThat(values).containsExactlyInAnyOrder(
            MappingStatus.MATCHED,
            MappingStatus.MISSING_VIEW,
            MappingStatus.MISSING_ENDPOINT,
            MappingStatus.API_ONLY,
            MappingStatus.STATIC_VIEW
        );
    }

    @Test
    void valueOf_returnsCorrectStatus() {
        assertThat(MappingStatus.valueOf("MATCHED")).isEqualTo(MappingStatus.MATCHED);
        assertThat(MappingStatus.valueOf("MISSING_VIEW")).isEqualTo(MappingStatus.MISSING_VIEW);
        assertThat(MappingStatus.valueOf("MISSING_ENDPOINT")).isEqualTo(MappingStatus.MISSING_ENDPOINT);
        assertThat(MappingStatus.valueOf("API_ONLY")).isEqualTo(MappingStatus.API_ONLY);
        assertThat(MappingStatus.valueOf("STATIC_VIEW")).isEqualTo(MappingStatus.STATIC_VIEW);
    }

    @Test
    void ordinal_isCorrect() {
        assertThat(MappingStatus.MATCHED.ordinal()).isEqualTo(0);
        assertThat(MappingStatus.MISSING_VIEW.ordinal()).isEqualTo(1);
        assertThat(MappingStatus.MISSING_ENDPOINT.ordinal()).isEqualTo(2);
        assertThat(MappingStatus.API_ONLY.ordinal()).isEqualTo(3);
        assertThat(MappingStatus.STATIC_VIEW.ordinal()).isEqualTo(4);
    }
}