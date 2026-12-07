package be.imgn.ecs.tests.changes;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

/// A stand-in for the milestone's spatial grid: it records what the broadphase inserted and moved.
@Singleton
public final class SpatialGrid {

    private final List<Long> inserted = new ArrayList<>();
    private final List<Long> moved = new ArrayList<>();

    /// Creates an empty grid.
    @Inject
    public SpatialGrid() {}

    /// Inserts an entity.
    ///
    /// @param entity the entity
    /// @param x its abscissa
    /// @param y its ordinate
    /// @param radius its radius
    public void insert(long entity, float x, float y, float radius) {
        inserted.add(entity);
    }

    /// Moves an entity.
    ///
    /// @param entity the entity
    /// @param x its abscissa
    /// @param y its ordinate
    public void move(long entity, float x, float y) {
        moved.add(entity);
    }

    /// Returns the entities inserted since the last call, and forgets them.
    ///
    /// @return the entities, in order
    public List<Long> inserted() {
        var taken = List.copyOf(inserted);
        inserted.clear();
        return taken;
    }

    /// Returns the entities moved since the last call, and forgets them.
    ///
    /// @return the entities, in order
    public List<Long> moved() {
        var taken = List.copyOf(moved);
        moved.clear();
        return taken;
    }
}
