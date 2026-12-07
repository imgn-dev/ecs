package be.imgn.ecs.tests.changes.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.tests.components.Position;

/// The nearest prey a hunter has considered so far.
@Component
public class Hunter {

    /// The prey, a handle in a plain long; `0` when none was considered.
    public long prey;

    /// The distance to the prey.
    public float distance = Float.MAX_VALUE;

    /// Keeps `entity` as the prey when it is nearer than the current one.
    ///
    /// @param entity the prey considered
    /// @param self the hunter's position
    /// @param other the prey's position
    public void consider(long entity, Position self, Position other) {
        var distance = (float) Math.hypot(other.x() - self.x(), other.y() - self.y());
        if (distance < this.distance) {
            this.distance = distance;
            prey = entity;
        }
    }
}
