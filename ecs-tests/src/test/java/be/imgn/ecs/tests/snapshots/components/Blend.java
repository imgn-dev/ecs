package be.imgn.ecs.tests.snapshots.components;

import be.imgn.ecs.Component;

/// A mixed component: a field and an accessor pair, both serialized.
@Component
public abstract class Blend {
    /// The weight.
    public int weight;

    /// Returns the alpha.
    ///
    /// @return the alpha
    public abstract double alpha();

    /// Sets the alpha.
    ///
    /// @param alpha the alpha
    public abstract void alpha(double alpha);
}
