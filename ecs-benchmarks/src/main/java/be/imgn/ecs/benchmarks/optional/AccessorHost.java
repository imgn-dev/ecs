package be.imgn.ecs.benchmarks.optional;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.Velocity;
import org.jspecify.annotations.Nullable;

/// The accessor-shape host: the milestone's `drift`.
final class AccessorHost {

    @OptionalAccessor
    void drift(Position position, @Nullable @Read Velocity velocity, @Delta float delta) {
        if (velocity != null) {
            position.x(position.x() + velocity.dx() * delta);
            position.y(position.y() + velocity.dy() * delta);
        }
    }
}
