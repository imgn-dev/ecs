package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A lifetime no observer observes, `Life`'s twin, in the accessor shape.
@Component
public interface Vigor {
    /// Returns the tick the entity expires at.
    ///
    /// @return the tick
    int expires();

    /// Sets the tick the entity expires at.
    ///
    /// @param expires the tick
    void expires(int expires);

    /// Returns the entity's scale.
    ///
    /// @return the scale
    float scale();

    /// Sets the entity's scale.
    ///
    /// @param scale the scale
    void scale(float scale);
}
