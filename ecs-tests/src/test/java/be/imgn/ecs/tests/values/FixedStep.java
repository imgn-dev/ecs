package be.imgn.ecs.tests.values;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The fixed update step of the vision's loop: its length, and the time accumulated towards the next one.
@Singleton
public final class FixedStep {

    private float length = 1;
    private float remainder;

    /// Creates a step of length 1 with nothing accumulated.
    @Inject
    public FixedStep() {}

    /// Returns the length of a step.
    ///
    /// @return the length
    public float length() {
        return length;
    }

    /// Returns the time accumulated since the last update tick.
    ///
    /// @return the remainder
    public float remainder() {
        return remainder;
    }

    /// Sets the step's length and the time accumulated since the last update tick.
    ///
    /// @param length the length
    /// @param remainder the remainder
    public void set(float length, float remainder) {
        this.length = length;
        this.remainder = remainder;
    }
}
