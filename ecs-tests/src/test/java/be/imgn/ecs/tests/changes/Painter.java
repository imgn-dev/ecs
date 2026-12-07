package be.imgn.ecs.tests.changes;

import be.imgn.ecs.After;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.tests.changes.components.Meter;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/// Writes scripted bits into `Meter.level` through its fields and into `Position.x` through its accessors, and throws
/// after writing a chosen entity.
@Singleton
public final class Painter {

    private final Map<Long, Integer> levels = new HashMap<>();
    private final Map<Long, Integer> abscissas = new HashMap<>();
    private final List<Long> painted = new ArrayList<>();
    private final List<Long> shifted = new ArrayList<>();
    private long failPaintAt;
    private long failShiftAt;

    /// Creates the host.
    @Inject
    public Painter() {}

    /// Sets the bits `paint` writes into an entity's level on its next runs.
    ///
    /// @param entity the entity
    /// @param bits the bits of the level
    public void level(long entity, int bits) {
        levels.put(entity, bits);
    }

    /// Sets the bits `shift` writes into an entity's abscissa on its next runs.
    ///
    /// @param entity the entity
    /// @param bits the bits of the abscissa
    public void abscissa(long entity, int bits) {
        abscissas.put(entity, bits);
    }

    /// Makes `paint` throw after writing an entity; `0` for never.
    ///
    /// @param entity the entity
    public void failPaintAt(long entity) {
        failPaintAt = entity;
    }

    /// Makes `shift` throw after writing an entity; `0` for never.
    ///
    /// @param entity the entity
    public void failShiftAt(long entity) {
        failShiftAt = entity;
    }

    /// Forgets every script.
    public void clear() {
        levels.clear();
        abscissas.clear();
        failPaintAt = 0;
        failShiftAt = 0;
    }

    /// Returns the entities `paint` wrote, in order, and forgets them.
    ///
    /// @return the entities
    public List<Long> painted() {
        var taken = List.copyOf(painted);
        painted.clear();
        return taken;
    }

    /// Returns the entities `shift` wrote, in order, and forgets them.
    ///
    /// @return the entities
    public List<Long> shifted() {
        var taken = List.copyOf(shifted);
        shifted.clear();
        return taken;
    }

    @Paint
    void paint(Meter meter, @EntityId long entity) {
        var bits = levels.get(entity);
        if (bits != null) {
            meter.level = Float.intBitsToFloat(bits);
            painted.add(entity);
        }
        if (entity == failPaintAt) {
            throw new IllegalStateException("paint failed at " + entity);
        }
    }

    @Paint
    @After(method = "paint")
    void shift(Position position, @EntityId long entity) {
        var bits = abscissas.get(entity);
        if (bits != null) {
            position.x(Float.intBitsToFloat(bits));
            shifted.add(entity);
        }
        if (entity == failShiftAt) {
            throw new IllegalStateException("shift failed at " + entity);
        }
    }
}
