package com.zwzl.cert;

import com.zwzl.common.ErrorCode;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 资格评定规则（何梓强，M2）：理论考试及格，且考核演练成绩已确认、AI 评分已完成、
 * 最高分不低于岗位演练及格线，才发证；有效期 = 签发日 + 岗位规定月数。
 */
@Component
public class CertificateEvaluator {

    public record Input(boolean examPassed, boolean drillConfirmed, boolean aiScoreDone,
                        double bestDrillScore, double drillPassScore, int certValidMonths) {}

    public record Result(boolean issued, ErrorCode reason, LocalDate issueDate, LocalDate expireDate) {}

    public Result evaluate(Input in, LocalDate today) {
        if (!in.examPassed()) return new Result(false, ErrorCode.CERT_EXAM_NOT_PASSED, null, null);
        if (!in.drillConfirmed() || !in.aiScoreDone())
            return new Result(false, ErrorCode.CERT_DRILL_NOT_CONFIRMED, null, null);
        if (in.bestDrillScore() < in.drillPassScore())
            return new Result(false, ErrorCode.CERT_DRILL_BELOW_PASS, null, null);
        return new Result(true, null, today, today.plusMonths(in.certValidMonths()));
    }

    /** 证书编号：岗位编码-年份-六位流水号 */
    public String certNo(String postCode, int year, long seq) {
        return String.format("%s-%d-%06d", postCode, year, seq);
    }
}
