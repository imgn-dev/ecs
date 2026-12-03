package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// An electric charge: a field class whose no-argument constructor passes a static constant, which is not stored, to
/// the other constructor.
@Component
public class Charge {

    static final int DEFAULT_VALUE = 3;

    /// The charge.
    public int value;

    /// Creates a charge.
    ///
    /// @param value the charge
    public Charge(int value) {
        this.value = value;
    }

    /// Creates the default charge.
    public Charge() {
        this(DEFAULT_VALUE);
    }
}
