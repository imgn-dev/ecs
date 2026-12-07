package be.imgn.ecs.benchmarks.iteration;

import be.imgn.ecs.After;
import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.VelocityFields;

/// The field-shape host of `IterationBenchmark`'s phased group: W1's `move` in the main phase, after a `drag` in the
/// phase before it and before a `bound` in the phase after it, with two constraints.
final class PhasedFieldHost {

    @FieldPreUpdate
    void drag(VelocityFields velocity, @Delta float delta) {
        velocity.dx -= velocity.dx * PhasedKernels.DRAG * delta;
        velocity.dy -= velocity.dy * PhasedKernels.DRAG * delta;
    }

    @FieldUpdate
    @After(method = "drag")
    void move(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        position.x += velocity.dx * delta;
        position.y += velocity.dy * delta;
    }

    @FieldPostUpdate
    @After(method = "move")
    void bound(PositionFields position) {
        position.x = Math.min(position.x, PhasedKernels.LIMIT);
        position.y = Math.max(position.y, -PhasedKernels.LIMIT);
    }
}
