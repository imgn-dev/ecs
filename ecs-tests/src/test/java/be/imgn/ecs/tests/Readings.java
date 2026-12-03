package be.imgn.ecs.tests;

import be.imgn.ecs.tests.components.Item;
import be.imgn.ecs.tests.components.Layer;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/// The component values the `Inspection` systems read, by entity and reading type.
@Singleton
public final class Readings {

    private final Map<Long, Map<Class<?>, Object>> readings = new HashMap<>();

    @Inject
    public Readings() {}

    void put(long entity, Object reading) {
        readings.computeIfAbsent(entity, _ -> new HashMap<>()).put(reading.getClass(), reading);
    }

    /// Returns what the last inspection read of an entity's component.
    <R> R get(long entity, Class<R> type) {
        var reading = readings.getOrDefault(entity, Map.of()).get(type);
        if (reading == null) {
            throw new AssertionError("No " + type.getSimpleName() + " read for entity " + entity);
        }
        return type.cast(reading);
    }

    /// Returns what the last inspection read of a component, by entity.
    <R> Map<Long, R> all(Class<R> type) {
        var all = new HashMap<Long, R>();
        readings.forEach((entity, read) -> {
            var reading = read.get(type);
            if (reading != null) {
                all.put(entity, type.cast(reading));
            }
        });
        return all;
    }

    /// Tells whether the last inspection read a component of an entity.
    boolean has(long entity, Class<?> type) {
        return readings.getOrDefault(entity, Map.of()).containsKey(type);
    }

    void clear() {
        readings.clear();
    }

    record PositionReading(float x, float y) {}

    record ChargeReading(int value) {}

    record StaminaReading(float current, float maximum) {}

    record MobReading(int armor, @Nullable Layer kind, int level, String name, float speed) {}

    record ShieldReading(float level) {}

    record SpriteReading(Layer layer, String name, int frame, boolean visible) {}

    record HealthReading(int points) {}

    record TargetReading(long entity) {}

    record InventoryReading(@Nullable List<Item> items) {}
}
