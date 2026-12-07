package be.imgn.ecs.tests.modules;

import be.imgn.ecs.Delta;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Velocity;
import be.imgn.ecs.tests.modules.components.Badge;
import be.imgn.inject.Inject;

/// Milestone 13's `Movement`, in a group of its own, with an observer sharing its instance.
public final class Stepper {

    private final Counts counts;

    /// Creates the host, counting the construction.
    ///
    /// @param counts the injector's counts
    @Inject
    public Stepper(Counts counts) {
        this.counts = counts;
        counts.add("stepper");
    }

    @Stepping
    void step(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @OnAdd(Badge.class)
    void badged(@EntityId long entity) {
        counts.add("badged");
    }
}
