package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Changed;
import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.changes.components.Hunter;
import be.imgn.ecs.tests.changes.components.Prey;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The milestone's `Hunting`, in a group of its own: each hunter considers the prey that moved since its last run.
@Singleton
public final class Hunting {

    private final Position other;

    /// Creates the host.
    ///
    /// @param world the world, for a detached position
    @Inject
    public Hunting(World world) {
        other = world.newValue(Position.class);
    }

    @Hunt
    void retarget(
            Hunter hunter,
            @Read Position position,
            @With(Prey.class) @Changed(Position.class) Query movedPrey,
            @Read Store<Position> positions) {
        for (var cursor = movedPrey.cursor(); cursor.next(); ) {
            positions.read(cursor, other);
            hunter.consider(cursor.entity(), position, other);
        }
    }
}
