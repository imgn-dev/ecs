package be.imgn.ecs.benchmarks.parallel;

/// The per-entity bodies the systems and their hand-written baselines share.
final class Kernels {

    /// The steps of the heavy body.
    static final int STEPS = 16;

    /// The factor of the heavy body over `Load` and `Link` components.
    static final float FACTOR = 0.999f;

    /// The offset per second of the heavy body over `Load` and `Link` components.
    static final float OFFSET = 0.001f;

    private Kernels() {}

    /// The heavy body: sixteen dependent multiply-add steps.
    ///
    /// @param x the state
    /// @param a the factor
    /// @param b the offset per second
    /// @param delta the time step
    /// @return the new state
    static float heavy(float x, float a, float b, float delta) {
        var state = x;
        var offset = b * delta;
        for (var step = 0; step < STEPS; step++) {
            state = state * a + offset;
        }
        return state;
    }
}
