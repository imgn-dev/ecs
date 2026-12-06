package be.imgn.ecs.benchmarks.optional;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.VelocityFields;
import org.jspecify.annotations.Nullable;

/// The field-shape host: the milestone's `drift`.
final class FieldHost {

    @OptionalField
    void drift(PositionFields position, @Nullable @Read VelocityFields velocity, @Delta float delta) {
        if (velocity != null) {
            position.x += velocity.dx * delta;
            position.y += velocity.dy * delta;
        }
    }
}
