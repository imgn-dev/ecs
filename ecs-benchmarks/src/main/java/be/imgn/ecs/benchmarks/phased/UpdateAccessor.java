package be.imgn.ecs.benchmarks.phased;

import be.imgn.ecs.After;
import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.Update;
import be.imgn.ecs.benchmarks.components.One;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Target;
import be.imgn.ecs.benchmarks.components.Velocity;

/// The accessor-shape systems of the `@Update` phase of `PhasedGroupBenchmark`: two to four components each.
final class UpdateAccessor {

    @Update
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @Update
    void weigh(One one, @Read Position position, @Read Velocity velocity) {
        one.value(position.x() * Kernels.HALF + velocity.dy());
    }

    @Update
    void aim(Target target, @Read Position position, @Read Velocity velocity, @Read One one) {
        target.entity(target.entity() ^ Float.floatToRawIntBits(position.y() + velocity.dx() * one.value()));
    }

    @Update
    @After(method = "move")
    void damp(Velocity velocity, @Read One one, @Delta float delta) {
        velocity.dx(velocity.dx() - velocity.dx() * Kernels.DRAG * delta + one.value() * Kernels.NUDGE);
        velocity.dy(velocity.dy() - velocity.dy() * Kernels.DRAG * delta);
    }
}
