package be.imgn.ecs.benchmarks.build.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.benchmarks.build.components.base.ShieldBase;

/// A shield, inheriting a `protected` accessor pair from a supertype in another package.
@Component
public abstract class Shield extends ShieldBase {
    /// Creates a shield.
    protected Shield() {}

    /// Adds strength.
    ///
    /// @param amount the strength added
    public void recharge(float amount) {
        strength(strength() + amount);
    }
}
