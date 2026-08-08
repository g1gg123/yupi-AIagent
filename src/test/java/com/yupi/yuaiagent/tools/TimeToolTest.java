package com.yupi.yuaiagent.tools;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class TimeToolTest {

    private static final Instant FIXED_INSTANT =
            Instant.parse("2026-08-08T06:30:25Z");

    private final TimeTool timeTool = new TimeTool(
            Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC)
    );

    @Test
    void shouldUseShanghaiWhenZoneIdIsNull() {
        String result = timeTool.getCurrentDateTime(null);

        Assertions.assertEquals(
                "当前日期时间：2026-08-08 14:30:25；"
                        + "时区：Asia/Shanghai；UTC 偏移：+08:00",
                result
        );
    }

    @Test
    void shouldUseShanghaiWhenZoneIdIsBlank() {
        String result = timeTool.getCurrentDateTime("   ");

        Assertions.assertEquals(
                "当前日期时间：2026-08-08 14:30:25；"
                        + "时区：Asia/Shanghai；UTC 偏移：+08:00",
                result
        );
    }

    @Test
    void shouldReturnUtcTime() {
        String result = timeTool.getCurrentDateTime("UTC");

        Assertions.assertEquals(
                "当前日期时间：2026-08-08 06:30:25；"
                        + "时区：UTC；UTC 偏移：+00:00",
                result
        );
    }

    @Test
    void shouldReturnNewYorkTime() {
        String result = timeTool.getCurrentDateTime("America/New_York");

        Assertions.assertEquals(
                "当前日期时间：2026-08-08 02:30:25；"
                        + "时区：America/New_York；UTC 偏移：-04:00",
                result
        );
    }

    @Test
    void shouldTrimZoneId() {
        String result = timeTool.getCurrentDateTime("  Europe/London  ");

        Assertions.assertEquals(
                "当前日期时间：2026-08-08 07:30:25；"
                        + "时区：Europe/London；UTC 偏移：+01:00",
                result
        );
    }

    @Test
    void shouldReturnFriendlyMessageForInvalidZoneId() {
        String result = timeTool.getCurrentDateTime("Shanghai");

        Assertions.assertEquals(
                "无效的时区 ID：Shanghai。"
                        + "请使用 IANA 时区，例如 Asia/Shanghai 或 UTC。",
                result
        );
    }
}