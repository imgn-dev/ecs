package be.imgn.ecs.tests;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.With;
import be.imgn.ecs.WithAny;
import be.imgn.ecs.Without;
import be.imgn.ecs.tests.components.Brain;
import be.imgn.ecs.tests.components.Burning;
import be.imgn.ecs.tests.components.Dead;
import be.imgn.ecs.tests.components.Enemy;
import be.imgn.ecs.tests.components.Frozen;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Poisoned;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Simulation;

/// The milestone's filters: method aspects, a reusable aspect, and an aspect-only system.
public final class Hazards {

    @Simulation
    @With(Enemy.class)
    @Without(Frozen.class)
    @WithAny({Burning.class, Poisoned.class})
    void hurt(Health health) {
        health.points--;
    }

    @Simulation
    @ActiveEnemy
    void think(Brain brain, @Read Position position) {
        brain.state += position.x() < 0 ? -1 : 1;
    }

    @Simulation
    @With(Dead.class)
    void bury(@EntityId long entity, Commands commands) {
        commands.destroy(entity);
    }
}
