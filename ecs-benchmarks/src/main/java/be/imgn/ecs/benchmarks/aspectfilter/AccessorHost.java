package be.imgn.ecs.benchmarks.aspectfilter;

import be.imgn.ecs.With;
import be.imgn.ecs.WithAny;
import be.imgn.ecs.Without;
import be.imgn.ecs.benchmarks.components.Burning;
import be.imgn.ecs.benchmarks.components.Enemy;
import be.imgn.ecs.benchmarks.components.Frozen;
import be.imgn.ecs.benchmarks.components.HealthPoints;
import be.imgn.ecs.benchmarks.components.Poisoned;

/// The accessor-shape host: the milestone's `hurt`.
final class AccessorHost {

    @AspectFilterAccessor
    @With(Enemy.class)
    @Without(Frozen.class)
    @WithAny({Burning.class, Poisoned.class})
    void hurt(HealthPoints health) {
        health.points(health.points() - 1);
    }
}
