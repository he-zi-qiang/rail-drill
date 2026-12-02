package com.zwzl.cert;

import com.zwzl.common.ErrorCode;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** 对应报告 6.3 节的单元测试 UT-12～UT-18 */
class CertificateEvaluatorTest {
    private final CertificateEvaluator ev = new CertificateEvaluator();
    private final LocalDate today = LocalDate.of(2026, 12, 1);

    @Test
    void score79IsRejected() {
        var r = ev.evaluate(new CertificateEvaluator.Input(true, true, true, 79, 80, 24), today);
        assertFalse(r.issued());
        assertEquals(ErrorCode.CERT_DRILL_BELOW_PASS, r.reason());
    }

    @Test
    void score80IsIssuedFor24Months() {
        var r = ev.evaluate(new CertificateEvaluator.Input(true, true, true, 80, 80, 24), today);
        assertTrue(r.issued());
        assertEquals(LocalDate.of(2028, 12, 1), r.expireDate());
    }

    @Test
    void unconfirmedDrillIsRejected() {
        var r = ev.evaluate(new CertificateEvaluator.Input(true, false, true, 95, 80, 24), today);
        assertEquals(ErrorCode.CERT_DRILL_NOT_CONFIRMED, r.reason());
    }

    @Test
    void certNoFormat() {
        assertEquals("STATION_AGENT-2026-000001", ev.certNo("STATION_AGENT", 2026, 1));
    }

    @Test
    void justBelowPassScoreIsRejected() {
        assertFalse(ev.evaluate(new CertificateEvaluator.Input(true, true, true, 79.99, 80, 24), today).issued());
    }

    @Test
    void examFailureIsReportedFirst() {
        var r = ev.evaluate(new CertificateEvaluator.Input(false, false, false, 0, 80, 24), today);
        assertEquals(ErrorCode.CERT_EXAM_NOT_PASSED, r.reason());
    }

    /** 月末签发时有效期落在目标月的最后一天 */
    @Test
    void monthEndIssueDate() {
        var r = ev.evaluate(new CertificateEvaluator.Input(true, true, true, 90, 80, 6), LocalDate.of(2026, 8, 31));
        assertEquals(LocalDate.of(2027, 2, 28), r.expireDate());
    }
}
