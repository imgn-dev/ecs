package be.imgn.ecs.tests.components.base;

/// A superclass in another package than its component, whose `protected` accessor pair generated code in the
/// component's package overrides but cannot call on a value: the value copy goes through `MethodHandle`s.
public abstract class ShieldBase {

    /// Creates a shield base.
    protected ShieldBase() {}

    /// Returns the strength.
    ///
    /// @return the strength
    protected abstract float strength();

    /// Sets the strength.
    ///
    /// @param strength the strength
    protected abstract void strength(float strength);
}
