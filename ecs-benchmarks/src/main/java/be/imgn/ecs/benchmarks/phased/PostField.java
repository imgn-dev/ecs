package be.imgn.ecs.benchmarks.phased;

import be.imgn.ecs.After;
import be.imgn.ecs.Before;
import be.imgn.ecs.Delta;
import be.imgn.ecs.PostUpdate;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.OneFields;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.TargetFields;
import be.imgn.ecs.benchmarks.components.VelocityFields;

/// The field-shape systems of the `@PostUpdate` phase of `PhasedGroupBenchmark`: two to four components each.
final class PostField {

    @PostUpdate
    @Before(value = PostAccessor.class, method = "weigh")
    void move(PositionFields position, @Read VelocityFields velocity, @Delta float delta) {
        position.x += velocity.dx * delta;
        position.y += velocity.dy * delta;
    }

    @PostUpdate
    @Before(value = PostAccessor.class, method = "aim")
    void weigh(OneFields one, @Read PositionFields position, @Read VelocityFields velocity) {
        one.value = position.x * Kernels.HALF + velocity.dy;
    }

    @PostUpdate
    @Before(value = PostAccessor.class, method = "damp")
    void aim(TargetFields target, @Read PositionFields position, @Read VelocityFields velocity, @Read OneFields one) {
        target.entity ^= Float.floatToRawIntBits(position.y + velocity.dx * one.value);
    }

    @PostUpdate
    @After(method = "move")
    void damp(VelocityFields velocity, @Read OneFields one, @Delta float delta) {
        velocity.dx = velocity.dx - velocity.dx * Kernels.DRAG * delta + one.value * Kernels.NUDGE;
        velocity.dy -= velocity.dy * Kernels.DRAG * delta;
    }
}
