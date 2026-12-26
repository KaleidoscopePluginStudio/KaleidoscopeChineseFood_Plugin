package ict.minesunshineone.chinesefood.plugin;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;

/** Immutable settings published at reload, never read Bukkit configuration on a region tick. */
public record FestivalSettings(Effects day, Effects night, Gift gift) {
    // A corn ristra costs six units. Never let the inverse recipe multiply corn.
    public static final int CORN_COST = 6;

    public static int cornCount(ConfigurationSection config) {
        section(config, "corn-ristra");
        return number(config, "corn-ristra.uncraft-count", CORN_COST, CORN_COST);
    }

    public static final FestivalSettings DEFAULT = new FestivalSettings(
            new Effects(List.of("*"), 300, 500, 0),
            new Effects(List.of("minecraft:levitation"), 200, 200, 0),
            new Gift(List.of(LocalDate.of(2026, 9, 25), LocalDate.of(2027, 9, 15), LocalDate.of(2028, 10, 3),
                    LocalDate.of(2029, 9, 22), LocalDate.of(2030, 9, 12), LocalDate.of(2031, 10, 1),
                    LocalDate.of(2032, 9, 19)), 3, "kaleidoscope_chinesefood:mooncake", 1));

    public record Effects(List<String> ids, int minTicks, int maxTicks, int amplifier) {
        public Effects { ids = List.copyOf(ids); }

        public int sampleTicks(ThreadLocalRandom random) {
            if (this.maxTicks <= this.minTicks) {
                return this.minTicks;
            }
            return (int) random.nextLong(this.minTicks, (long) this.maxTicks + 1L);
        }
    }

    public record Gift(List<LocalDate> dates, int days, String item, int count) {
        public Gift { dates = List.copyOf(dates); }

        public boolean active(LocalDate today) {
            for (LocalDate start : dates) {
                long elapsed = today.toEpochDay() - start.toEpochDay();
                if (elapsed >= 0 && elapsed < days) return true;
            }
            return false;
        }
    }

    public FestivalSettings read(ConfigurationSection config, Logger log) {
        return new FestivalSettings(
                retain(day, log, () -> effects(config, "mooncake.day", DEFAULT.day)),
                retain(night, log, () -> effects(config, "mooncake.night", DEFAULT.night)),
                retain(gift, log, () -> gift(config)));
    }

    private static <T> T retain(T previous, Logger log, Supplier<T> read) {
        try {
            return read.get();
        } catch (IllegalArgumentException error) {
            log.warning("config.yml: " + error.getMessage() + "，该组保留上次有效设置");
            return previous;
        }
    }

    private static Effects effects(ConfigurationSection config, String path, Effects defaults) {
        section(config, "mooncake");
        section(config, path);
        String key = path + ".effects";
        var ids = new LinkedHashSet<String>();
        for (Object value : list(config, key, defaults.ids)) {
            ids.add("*".equals(value) ? "*" : id(value, key));
        }
        int min = number(config, path + ".min-duration-ticks", defaults.minTicks, Integer.MAX_VALUE);
        int max = number(config, path + ".max-duration-ticks", defaults.maxTicks, Integer.MAX_VALUE);
        if (min > max) throw new IllegalArgumentException(path + " 最小时长不能大于最大时长");
        String amp = path + ".amplifier";
        Object value = config.get(amp, defaults.amplifier);
        if (!(value instanceof Integer level) || level < 0 || level > 255) {
            throw new IllegalArgumentException(amp + " 必须为 0–255 的整数");
        }
        return new Effects(List.copyOf(ids), min, max, level);
    }

    private static Gift gift(ConfigurationSection config) {
        String path = "mid-autumn-gift";
        section(config, path);
        Gift defaults = DEFAULT.gift;
        var dates = new LinkedHashSet<LocalDate>();
        for (Object value : list(config, path + ".dates", defaults.dates.stream().map(LocalDate::toString).toList())) {
            try {
                if (!(value instanceof String text) || !text.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                    throw new IllegalArgumentException(path + ".dates 必须为加引号的 yyyy-MM-dd 日期列表");
                }
                dates.add(LocalDate.parse(text));
            } catch (DateTimeParseException badDate) {
                throw new IllegalArgumentException(path + ".dates 日期无效: " + value);
            }
        }
        String item = id(config.get(path + ".item", defaults.item), path + ".item");
        if (item.equals("minecraft:air")) throw new IllegalArgumentException(path + ".item 不能是空气");
        return new Gift(List.copyOf(dates), number(config, path + ".duration-days", defaults.days, 366), item,
                number(config, path + ".count", defaults.count, 64));
    }

    private static String id(Object value, String key) {
        if (value instanceof String text && text.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) return text;
        throw new IllegalArgumentException(key + " 需要完整的命名空间 ID");
    }

    private static List<?> list(ConfigurationSection config, String key, List<?> fallback) {
        if (config.get(key, fallback) instanceof List<?> values) return values;
        throw new IllegalArgumentException(key + " 必须是列表");
    }

    private static void section(ConfigurationSection config, String key) {
        if (config.get(key) != null && !config.isConfigurationSection(key)) {
            throw new IllegalArgumentException(key + " 必须是配置节");
        }
    }

    private static int number(ConfigurationSection config, String key, int fallback, int max) {
        if (config.get(key, fallback) instanceof Integer value && value >= 1 && value <= max) return value;
        throw new IllegalArgumentException(key + " 必须为 1–" + max + " 的整数");
    }
}
