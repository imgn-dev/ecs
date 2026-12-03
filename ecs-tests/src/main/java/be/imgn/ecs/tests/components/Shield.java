package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.tests.components.base.ShieldBase;

/// A shield: an abstract class whose only stored member is an accessor pair inherited, `protected`, from a
/// superclass in another package.
@Component
public abstract class Shield extends ShieldBase {

    /// The strength regained per second.
    public static final float RECHARGE = 0.5f;

    /// Creates a shield.
    public Shield() {}

    /// Returns the strength.
    ///
    /// @return the strength
    public float level() {
        return strength();
    }

    /// Sets the strength.
    ///
    /// @param level the strength
    public void level(float level) {
        strength(level);
    }

    /// Regains strength over a time step.
    ///
    /// @param delta the time step
    public void charge(float delta) {
        strength(strength() + RECHARGE * delta);
    }
}
