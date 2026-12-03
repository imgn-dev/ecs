package be.imgn.ecs.tests;

import be.imgn.ecs.Read;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// A singleton host shared with application code, which injects the world directly.
@Singleton
public final class Spawner {

    private final World world;
    private int seen;

    @Inject
    public Spawner(World world) {
        this.world = world;
    }

    /// Application code: creates an entity at a position.
    long spawn(Position at) {
        var entity = world.create();
        world.add(entity, at);
        return entity;
    }

    World world() {
        return world;
    }

    int seen() {
        return seen;
    }

    @Scoring
    void count(@Read Position position) {
        seen++;
    }
}
