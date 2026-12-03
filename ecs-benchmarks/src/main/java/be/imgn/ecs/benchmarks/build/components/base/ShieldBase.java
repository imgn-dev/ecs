package be.imgn.ecs.benchmarks.build.components.base;

/// The supertype of `Shield`, declaring its `protected` accessor pair.
public abstract class ShieldBase {
    /// Creates the supertype.
    protected ShieldBase() {}

    /// Returns the shield's strength.
    ///
    /// @return the strength
    protected abstract float strength();

    /// Sets the shield's strength.
    ///
    /// @param strength the strength
    protected abstract void strength(float strength);
}
