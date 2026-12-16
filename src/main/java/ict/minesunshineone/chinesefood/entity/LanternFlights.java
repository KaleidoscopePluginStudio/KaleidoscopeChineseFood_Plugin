package ict.minesunshineone.chinesefood.entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;

/** Global to this plugin instance. Never run entity, event or scheduler code under this lock. */
final class LanternFlights<T> {
    record Limits(int maxActive, int lifetime) {
        private static final int DEFAULT_LIFETIME = 400;
        static final Limits DEFAULT = new Limits(0, DEFAULT_LIFETIME);

        Limits read(ConfigurationSection config, Logger log) {
            if (config.get("lantern") != null && !config.isConfigurationSection("lantern")) {
                log.warning("config.yml: lantern 必须是配置节，保留上次设置");
                return this;
            }
            return new Limits(readInt(config, log, "lantern.max-active", 0, DEFAULT.maxActive, maxActive),
                    readInt(config, log, "lantern.lifetime-ticks", 1, DEFAULT.lifetime, lifetime));
        }

        private static int readInt(ConfigurationSection config, Logger log, String key, int min, int fallback, int previous) {
            Object raw = config.get(key);
            if (raw == null) return fallback;
            if (raw instanceof Integer value && value >= min) return value;
            log.warning("config.yml: " + key + " 必须是 >= " + min + " 的 32 位整数，保留上次设置");
            return previous;
        }
    }

    private final Map<UUID, T> active = new HashMap<>();
    private volatile Limits limits = Limits.DEFAULT;
    private int pending;
    private boolean closed;

    void reload(ConfigurationSection config, Logger log) {
        Limits next = limits.read(config, log);
        synchronized (this) {
            if (!closed) limits = next;
        }
    }

    synchronized boolean available() {
        return !closed && (limits.maxActive == 0 || (long) active.size() + pending < limits.maxActive);
    }

    synchronized Reservation reserve() {
        if (!available()) return null;
        pending++;
        return new Reservation(limits);
    }

    final class Reservation implements AutoCloseable {
        private final Limits snapshot;
        private boolean pendingLaunch = true;

        private Reservation(Limits snapshot) { this.snapshot = snapshot; }

        int lifetime() { return snapshot.lifetime; }

        boolean attach(UUID id, T flight) {
            synchronized (LanternFlights.this) {
                if (!pendingLaunch) return false;
                close();
                return !closed && limits == snapshot && (snapshot.maxActive == 0 || active.size() < snapshot.maxActive)
                        && active.putIfAbsent(id, flight) == null;
            }
        }

        boolean current(UUID id, T flight) {
            synchronized (LanternFlights.this) {
                return !closed && limits == snapshot && active.get(id) == flight
                        && (snapshot.maxActive == 0 || active.size() <= snapshot.maxActive);
            }
        }

        @Override
        public void close() {
            synchronized (LanternFlights.this) {
                if (pendingLaunch) {
                    pendingLaunch = false;
                    pending--;
                }
            }
        }
    }

    // Restored flights already paid for their launch. They count towards the limit, but
    // lowering it must not destroy them or leave an unscheduled display in the world.
    synchronized boolean restore(UUID id, T flight) {
        return !closed && active.putIfAbsent(id, flight) == null;
    }

    synchronized T get(UUID id) { return active.get(id); }
    synchronized boolean isEmpty() { return active.isEmpty(); }
    synchronized boolean remove(UUID id, T flight) { return active.remove(id, flight); }

    synchronized List<T> close() {
        closed = true;
        List<T> snapshot = List.copyOf(active.values());
        active.clear();
        return snapshot;
    }
}
