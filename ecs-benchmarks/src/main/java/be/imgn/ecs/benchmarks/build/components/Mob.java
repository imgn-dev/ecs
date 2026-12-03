package be.imgn.ecs.benchmarks.build.components;

import be.imgn.ecs.Component;

/// A mob, in both shapes at once: a field inherited from a non-component supertype, a field and an accessor pair of
/// its own, a concrete method using both, and a default set through the setter.
@Component
public abstract class Mob extends Body {
    /// The name.
    public String name = "";

    Mob() {
        speed(1);
    }

    /// Returns the speed.
    ///
    /// @return the speed
    public abstract float speed();

    /// Sets the speed.
    ///
    /// @param speed the speed
    public abstract void speed(float speed);

    /// Returns the speed slowed down by the armor.
    ///
    /// @return the pace
    public float pace() {
        return speed() / (1 + armor);
    }
}
