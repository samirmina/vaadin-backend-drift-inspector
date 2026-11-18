package com.backendmcp.dto;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DriftReportDtoTest {

    @Test
    void testDtoConstructionWithAllArgs() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        DriftReportDto dto = new DriftReportDto(
                id, "/backend", "/vaadin",
                0, 1, 2, 3, 4, 5, 6, now, now, now
        );

        assertEquals(id, dto.getId());
        assertEquals("/backend", dto.getBackendRoot());
        assertEquals("/vaadin", dto.getVaadinRoot());
        assertEquals(0, dto.getOrphanedBindingsCount());
        assertEquals(1, dto.getMissingUiFeaturesCount());
        assertEquals(2, dto.getStructuralIssuesCount());
        assertEquals(3, dto.getSecurityDriftsCount());
        assertEquals(4, dto.getOpenApiDriftsCount());
        assertEquals(5, dto.getTotalEndpoints());
        assertEquals(6, dto.getTotalVaadinPages());
        assertEquals(now, dto.getScanTimestamp());
        assertEquals(now, dto.getCreatedAt());
        assertEquals(now, dto.getUpdatedAt());
    }

    @Test
    void testDtoNoArgsConstruction() {
        DriftReportDto dto = new DriftReportDto();
        assertNotNull(dto);
        assertNull(dto.getId());
        assertNull(dto.getBackendRoot());
        assertNull(dto.getVaadinRoot());
    }

    @Test
    void testDtoSettersAndGetters() {
        DriftReportDto dto = new DriftReportDto();
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();

        dto.setId(id);
        dto.setBackendRoot("/backend");
        dto.setVaadinRoot("/vaadin");
        dto.setOrphanedBindingsCount(10);
        dto.setMissingUiFeaturesCount(5);
        dto.setStructuralIssuesCount(3);
        dto.setSecurityDriftsCount(2);
        dto.setOpenApiDriftsCount(1);
        dto.setTotalEndpoints(20);
        dto.setTotalVaadinPages(15);
        dto.setScanTimestamp(now);
        dto.setCreatedAt(now);
        dto.setUpdatedAt(now);

        assertEquals(id, dto.getId());
        assertEquals("/backend", dto.getBackendRoot());
        assertEquals("/vaadin", dto.getVaadinRoot());
        assertEquals(10, dto.getOrphanedBindingsCount());
        assertEquals(5, dto.getMissingUiFeaturesCount());
        assertEquals(3, dto.getStructuralIssuesCount());
        assertEquals(2, dto.getSecurityDriftsCount());
        assertEquals(1, dto.getOpenApiDriftsCount());
        assertEquals(20, dto.getTotalEndpoints());
        assertEquals(15, dto.getTotalVaadinPages());
        assertEquals(now, dto.getScanTimestamp());
        assertEquals(now, dto.getCreatedAt());
        assertEquals(now, dto.getUpdatedAt());
    }

    @Test
    void testDtoEqualsAndHashCode() {
        UUID id = UUID.randomUUID();
        DriftReportDto dto1 = new DriftReportDto(id, "/backend", "/vaadin", 0, 0, 0, 0, 0, 0, 0, null, null, null);
        DriftReportDto dto2 = new DriftReportDto(id, "/other", "/other", 99, 99, 99, 99, 99, 99, 99, null, null, null);

        assertEquals(dto1, dto2);
        assertEquals(dto1.hashCode(), dto2.hashCode());

        DriftReportDto dto3 = new DriftReportDto(UUID.randomUUID(), "/backend", "/vaadin", 0, 0, 0, 0, 0, 0, 0, null, null, null);
        assertNotEquals(dto1, dto3);
    }

    @Test
    void testDtoToString() {
        UUID id = UUID.randomUUID();
        DriftReportDto dto = new DriftReportDto(id, "/backend", "/vaadin", 0, 0, 0, 0, 0, 0, 0, null, null, null);

        String str = dto.toString();
        assertNotNull(str);
        assertTrue(str.contains("DriftReportDto"));
        assertTrue(str.contains(id.toString()));
    }
}
