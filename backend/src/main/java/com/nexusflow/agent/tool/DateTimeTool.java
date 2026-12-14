package com.nexusflow.agent.tool;

import com.nexusflow.agent.domain.dto.ToolDescriptor;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 实时日期时间与时区换算工具
 */
@Component
public class DateTimeTool implements AgentTool {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z");

    @Override
    public String getName() {
        return "datetime_tool";
    }

    @Override
    public ToolDescriptor getDescriptor() {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", Map.of(
                "timezone", Map.of("type", "string", "description", "可选时区，默认 Asia/Shanghai，例如 UTC、America/New_York"),
                "daysOffset", Map.of("type", "integer", "description", "可选天数偏移，如 7 表示7天后，-3 表示3天前")
        ));

        return ToolDescriptor.builder()
                .name(getName())
                .displayName("时间与日期推算")
                .description("获取当前实时日期时间、星期几、时间戳，支持指定时区与天数偏移计算")
                .category("UTILITY")
                .parametersSchema(schema)
                .exampleInput("{\"timezone\": \"Asia/Shanghai\", \"daysOffset\": 7}")
                .build();
    }

    @Override
    public String execute(Map<String, Object> arguments) {
        String tz = "Asia/Shanghai";
        int daysOffset = 0;
        if (arguments != null) {
            if (arguments.get("timezone") != null && !String.valueOf(arguments.get("timezone")).isBlank()) {
                tz = String.valueOf(arguments.get("timezone")).trim();
            }
            if (arguments.get("daysOffset") != null) {
                try {
                    daysOffset = Integer.parseInt(String.valueOf(arguments.get("daysOffset")));
                } catch (NumberFormatException ignored) {
                }
            }
        }

        ZoneId zoneId;
        try {
            zoneId = ZoneId.of(tz);
        } catch (Exception ex) {
            zoneId = ZoneId.of("Asia/Shanghai");
            tz = "Asia/Shanghai";
        }

        ZonedDateTime now = ZonedDateTime.now(zoneId);
        ZonedDateTime target = now.plusDays(daysOffset);
        String weekDay = target.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.CHINA);

        if (daysOffset == 0) {
            return String.format("当前时间（%s）: %s（%s），Unix 秒级时间戳: %d",
                    tz, target.format(FMT), weekDay, target.toEpochSecond());
        }
        return String.format("基准时间（%s）: %s；偏移 %+d 天后为: %s（%s）",
                tz, now.format(FMT), daysOffset, target.format(FMT), weekDay);
    }
}
