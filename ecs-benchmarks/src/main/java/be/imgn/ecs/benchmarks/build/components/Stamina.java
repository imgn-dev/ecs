package be.imgn.ecs.benchmarks.build.components;

import be.imgn.ecs.Component;

/// Stamina, in the field shape: a public field and a private one, both set by a package-private constructor.
@Component
public class Stamina {
    private static final float FULL = 100;

    /// The stamina left.
    public float current;

    private float max;

    Stamina() {
        max = FULL;
        current = FULL;
    }

    /// Returns the maximum.
    ///
    /// @return the maximum
    public float max() {
        return max;
    }
}
