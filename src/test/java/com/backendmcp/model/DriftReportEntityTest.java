package com.backendmcp.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DriftReportEntityTest {

    @Test
    void constructorsGettersSettersEqualsHashCode() {
        DriftReportEntity e = new DriftReportEntity();
        UUID id = UUID.randomUUID();
        Instant scan = Instant.parse("2026-11-20T00:00:00Z");
        Instant custom = Instant.parse("2026-11-20T01:00:00Z");

        e.setId(id);
        e.setBackendRoot("/b");
        e.setVaadinRoot("/v");
        e.setOrphanedBindingsCount(1);
        e.setMissingUiFeaturesCount(2);
        e.setStructuralIssuesCount(3);
        e.setSecurityDriftsCount(4);
        e.setOpenApiDriftsCount(5);
        e.setTotalEndpoints(6);
        e.setTotalVaadinPages(7);
        e.setScanTimestamp(scan);
        e.setCreatedAt(custom);
        e.setUpdatedAt(custom);

        assertEquals(id, e.getId());
        assertEquals("/b", e.getBackendRoot());
        assertEquals("/v", e.getVaadinRoot());
        assertEquals(1, e.getOrphanedBindingsCount());
        assertEquals(2, e.getMissingUiFeaturesCount());
        assertEquals(3, e.getStructuralIssuesCount());
        assertEquals(4, e.getSecurityDriftsCount());
        assertEquals(5, e.getOpenApiDriftsCount());
        assertEquals(6, e.getTotalEndpoints());
        assertEquals(7, e.getTotalVaadinPages());
        assertEquals(scan, e.getScanTimestamp());
        assertEquals(custom, e.getCreatedAt());
        assertEquals(custom, e.getUpdatedAt());

        DriftReportEntity ctor = new DriftReportEntity("/b2", "/v2");
        assertEquals("/b2", ctor.getBackendRoot());
        assertEquals("/v2", ctor.getVaadinRoot());
        assertNotNull(ctor.getScanTimestamp());
        assertEquals(0, ctor.getOrphanedBindingsCount());

        DriftReportEntity same = new DriftReportEntity();
        same.setId(id);
        DriftReportEntity other = new DriftReportEntity();
        other.setId(UUID.randomUUID());
        DriftReportEntity nullId = new DriftReportEntity();

        assertEquals(e, e);
        assertEquals(e, same);
        assertEquals(e.hashCode(), same.hashCode());
        assertNotEquals(e, other);
        assertNotEquals(e, null);
        assertNotEquals(e, "x");
        assertNotEquals(e, nullId);
        assertNotEquals(nullId, e);
    }
}
