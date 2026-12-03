package be.imgn.ecs.tests;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Portal;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Three systems, run in declaration order: `settle` records an arrival and flushes, `wear` writes health and
/// records, and `strike`, when armed, records a destruction and throws.
@Singleton
public final class Saboteur {

    private final Spot at = new Spot();
    private boolean armed;

    @Inject
    public Saboteur() {}

    /// Makes `strike` throw, or not.
    void arm(boolean armed) {
        this.armed = armed;
    }

    @Faulty
    @Flush
    void settle(@Read Portal portal, Commands commands, Store<Position> positions) {
        at.x(portal.x());
        at.y(portal.y());
        positions.add(commands, commands.create(), at);
    }

    @Faulty
    void wear(Health health, @EntityId long entity, Commands commands, Store<Enemy> enemies) {
        health.points--;
        enemies.add(commands, entity);
        commands.create();
    }

    @Faulty
    void strike(@Read Health health, @EntityId long entity, Commands commands) {
        if (armed) {
            commands.destroy(entity);
            throw new Sabotage();
        }
    }

    /// What `strike` throws.
    static final class Sabotage extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Sabotage() {
            super("sabotage");
        }
    }
}
