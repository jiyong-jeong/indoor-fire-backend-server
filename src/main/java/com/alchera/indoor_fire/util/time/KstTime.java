package com.alchera.indoor_fire.util.time;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * DB에는 timestamp 값(detectedAt, eventTime 등)이 UTC 로 저장되므로, 표시·집계 경계에서
 * KST(Asia/Seoul) 정합성을 맞추기 위한 공용 유틸. (FSIF-1462)
 *
 * <p>KST 는 DST 가 없어 고정 +9h 이지만, 의도를 드러내고 확장에 안전하도록 ZoneId 기반으로 변환한다.
 */
public final class KstTime {

    public static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final ZoneOffset UTC = ZoneOffset.UTC;

    private KstTime() {}

    /** UTC 로 저장된 시각을 KST 벽시계 시각으로 변환. */
    public static LocalDateTime toKst(LocalDateTime utc) {
        if (utc == null) return null;
        return utc.atZone(UTC).withZoneSameInstant(KST).toLocalDateTime();
    }

    /** KST 벽시계 시각을 UTC 저장값 기준으로 변환(조회 경계 계산용). */
    public static LocalDateTime toUtc(LocalDateTime kst) {
        if (kst == null) return null;
        return kst.atZone(KST).withZoneSameInstant(UTC).toLocalDateTime();
    }

    /** UTC 로 저장된 시각을 KST 로 변환해 포맷팅. 값이 없으면 null. */
    public static String formatKst(LocalDateTime utc, DateTimeFormatter formatter) {
        LocalDateTime kst = toKst(utc);
        return kst == null ? null : kst.format(formatter);
    }

    /** KST 기준 날짜의 시작(00:00:00)에 해당하는 UTC 저장값 경계. */
    public static LocalDateTime kstStartOfDayToUtc(LocalDate kstDate) {
        return toUtc(kstDate.atStartOfDay());
    }

    /** KST 기준 날짜의 끝(23:59:59)에 해당하는 UTC 저장값 경계. */
    public static LocalDateTime kstEndOfDayToUtc(LocalDate kstDate) {
        return toUtc(kstDate.atTime(23, 59, 59));
    }
}
