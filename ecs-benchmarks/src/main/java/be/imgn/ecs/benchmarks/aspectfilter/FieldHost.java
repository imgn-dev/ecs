package be.imgn.ecs.benchmarks.aspectfilter;

import be.imgn.ecs.With;
import be.imgn.ecs.WithAny;
import be.imgn.ecs.Without;
import be.imgn.ecs.benchmarks.components.Burning;
import be.imgn.ecs.benchmarks.components.Enemy;
import be.imgn.ecs.benchmarks.components.Frozen;
import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.Poisoned;

/// The field-shape host: the milestone's `hurt`.
final class FieldHost {

    @AspectFilterField
    @With(Enemy.class)
    @Without(Frozen.class)
    @WithAny({Burning.class, Poisoned.class})
    void hurt(Health health) {
        health.points--;
    }
}
