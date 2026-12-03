package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// Stamina spent by actions and regained over time: a field class with a public and a private field, whose defaults
/// its package-private constructor sets.
@Component
public class Stamina {

    /// The stamina a new value starts with, and its maximum.
    public static final float START = 10;

    /// The stamina left.
    public float current;

    // Private: generated code reaches it through a VarHandle.
    private float maximum;

    Stamina() {
        current = START;
        maximum = START;
    }

    /// Returns the most stamina there can be.
    ///
    /// @return the maximum
    public float maximum() {
        return maximum;
    }

    /// Raises the maximum and fills the stamina up to it.
    ///
    /// @param amount the amount to raise the maximum by
    public void train(float amount) {
        maximum += amount;
        current = maximum;
    }

    /// Regains stamina, never beyond the maximum.
    ///
    /// @param amount the amount to regain
    public void regain(float amount) {
        current = Math.min(maximum, current + amount);
    }
}
