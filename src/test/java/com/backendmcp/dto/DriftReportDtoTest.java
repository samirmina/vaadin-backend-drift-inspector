package com.backendmcp.dto;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DriftReportDtoTest {

    @Test
    void gettersSettersEqualsHashCodeToString() {
        DriftReportDto dto = new DriftReportDto();
        UUID id = UUID.randomUUID();
        Instant now = Instant.parse("2026-11-20T00:00:00Z");
        dto.setId(id);
        dto.setBackendRoot("/b");
        dto.setVaadinRoot("/v");
        dto.setOrphanedBindingsCount(1);
        dto.setMissingUiFeaturesCount(2);
        dto.setStructuralIssuesCount(3);
        dto.setSecurityDriftsCount(4);
        dto.setOpenApiDriftsCount(5);
        dto.setTotalEndpoints(6);
        dto.setTotalVaadinPages(7);
        dto.setScanTimestamp(now);
        dto.setCreatedAt(now);
        dto.setUpdatedAt(now);

        assertEquals(id, dto.getId());
        assertEquals("/b", dto.getBackendRoot());
        assertEquals("/v", dto.getVaadinRoot());
        assertEquals(1, dto.getOrphanedBindingsCount());
        assertEquals(2, dto.getMissingUiFeaturesCount());
        assertEquals(3, dto.getStructuralIssuesCount());
        assertEquals(4, dto.getSecurityDriftsCount());
        assertEquals(5, dto.getOpenApiDriftsCount());
        assertEquals(6, dto.getTotalEndpoints());
        assertEquals(7, dto.getTotalVaadinPages());
        assertEquals(now, dto.getScanTimestamp());
        assertEquals(now, dto.getCreatedAt());
        assertEquals(now, dto.getUpdatedAt());

        DriftReportDto same = new DriftReportDto(id, "/b", "/v", 1,2,3,4,5,6,7, now, now, now);
        DriftReportDto otherId = new DriftReportDto(UUID.randomUUID(), "/b", "/v", 1,2,3,4,5,6,7, now, now, now);
        DriftReportDto nullId = new DriftReportDto();

        assertEquals(dto, dto);
        assertEquals(dto, same);
        assertEquals(dto.hashCode(), same.hashCode());
        assertNotEquals(dto, otherId);
        assertNotEquals(dto, null);
        assertNotEquals(dto, "x");
        assertNotEquals(dto, nullId);
        assertNotEquals(nullId, dto);

        String s = dto.toString();
        assertTrue(s.contains("DriftReportDto"));
        assertTrue(s.contains("/b"));
    }
}
