package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Added;
import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.With;
import be.imgn.ecs.tests.changes.components.Body;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The milestone's `Broadphase`, in [Physics] and its phase [PostPhysics]: it inserts new bodies and moves bodies
/// whose position changed.
@Singleton
public final class Broadphase {

    private final SpatialGrid grid;

    /// Creates the host.
    ///
    /// @param grid the grid it maintains
    @Inject
    public Broadphase(SpatialGrid grid) {
        this.grid = grid;
    }

    @Physics
    @Added(Body.class)
    void insert(@Read Body body, @Read Position position, @EntityId long entity) {
        grid.insert(entity, position.x(), position.y(), body.radius);
    }

    @PostPhysics
    @Changed(Position.class)
    @With(Body.class)
    void move(@Read Position position, @EntityId long entity) {
        grid.move(entity, position.x(), position.y());
    }
}
