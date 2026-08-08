package com.yupi.yuaiagent.tools;


import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.time.*;
import java.time.format.DateTimeFormatter;

/**
 * 获取当前时间的tool
 * TimeTool
 */
public class TimeTool {
    private static final String DEFAULT_ZONE_ID ="Asia/Shanghai";

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final DateTimeFormatter OFFSET_FORMATTER = DateTimeFormatter.ofPattern("xxx");

    private final Clock clock;

    public TimeTool() {
        this(Clock.systemUTC());
    }


    public TimeTool(Clock clock) {
        this.clock = clock;
    }

    @Tool(
            name = "getCurrentDateTime",
            description = "Get the current date and time for an IANA time-zone ID. "
                    + "If zoneId is omitted, null, or blank, Asia/Shanghai is used."
    )
    public String getCurrentDateTime(
            @ToolParam(
                    description = "Optional IANA time-zone ID, for example "
                            + "Asia/Shanghai, UTC, Europe/London, or America/New_York",
                    required = false
            ) String zoneId) {

        String resolvedZoneId = resolveZoneId(zoneId);

        try {
            ZoneId zone = ZoneId.of(resolvedZoneId);
            //读取绝对瞬间，再显示转换成目标时区
            ZonedDateTime dateTime = Instant.now(clock).atZone(zone);

            return "当前日期时间：" + dateTime.format(DATE_TIME_FORMATTER)
                    + "；时区：" + zone.getId()
                    + "；UTC 偏移：" + dateTime.format(OFFSET_FORMATTER);
        } catch (DateTimeException exception) {
            return "无效的时区 ID：" + resolvedZoneId
                    + "。请使用 IANA 时区，例如 Asia/Shanghai 或 UTC。";
        }
    }

    private String resolveZoneId(String zoneId) {
        if (zoneId == null || zoneId.isBlank()) {
            return DEFAULT_ZONE_ID;
        }
        return zoneId.trim();
    }
}
