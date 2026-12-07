package be.imgn.ecs.benchmarks.iteration;

import be.imgn.ecs.After;
import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;

/// The accessor-shape host of `IterationBenchmark`'s phased group: W1's `move` in the main phase, after a `drag` in
/// the phase before it and before a `bound` in the phase after it, with two constraints.
final class PhasedAccessorHost {

    @AccessorPreUpdate
    void drag(Velocity velocity, @Delta float delta) {
        velocity.dx(velocity.dx() - velocity.dx() * PhasedKernels.DRAG * delta);
        velocity.dy(velocity.dy() - velocity.dy() * PhasedKernels.DRAG * delta);
    }

    @AccessorUpdate
    @After(method = "drag")
    void move(Position position, @Read Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }

    @AccessorPostUpdate
    @After(method = "move")
    void bound(Position position) {
        position.x(Math.min(position.x(), PhasedKernels.LIMIT));
        position.y(Math.max(position.y(), -PhasedKernels.LIMIT));
    }
}
