package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class SecurityDeepScanReportMutationTest {
    @Test
    void countsAndFlags() {
        SecurityFinding c = new SecurityFinding(SecurityCategory.SQL_INJECTION,SecuritySeverity.CRITICAL,"R1","C","m","d","r");
        SecurityFinding h = new SecurityFinding(SecurityCategory.SQL_INJECTION,SecuritySeverity.HIGH,"R2","C","m","d","r");
        SecurityFinding m = new SecurityFinding(SecurityCategory.AUTHENTICATION,SecuritySeverity.MEDIUM,"R3","C","m","d","r");
        SecurityFinding l = new SecurityFinding(SecurityCategory.CSRF,SecuritySeverity.LOW,"R4","C","m","d","r");
        SecurityDeepScanReport r = new SecurityDeepScanReport(List.of(c,h,m,l));
        assertEquals(4, r.getTotalFindings());
        assertEquals(1, r.getCriticalCount());
        assertEquals(1, r.getHighCount());
        assertEquals(1, r.getMediumCount());
        assertEquals(1, r.getLowCount());
        assertTrue(r.hasCriticalFindings());
        Map<SecurityCategory, Long> byCat = r.getFindingsByCategory();
        assertEquals(2L, byCat.get(SecurityCategory.SQL_INJECTION));
        assertEquals(1L, byCat.get(SecurityCategory.AUTHENTICATION));
        Map<SecuritySeverity, Long> bySev = r.getFindingsBySeverity();
        assertEquals(1L, bySev.get(SecuritySeverity.CRITICAL));
        assertEquals(4, r.getFindings().size());
    }
    @Test
    void noCritical() {
        SecurityDeepScanReport r = new SecurityDeepScanReport(List.of(
            new SecurityFinding(SecurityCategory.CSRF,SecuritySeverity.HIGH,"R","C","m","d","r")));
        assertFalse(r.hasCriticalFindings());
        assertEquals(0, r.getCriticalCount());
        assertEquals(1, r.getHighCount());
    }
}
