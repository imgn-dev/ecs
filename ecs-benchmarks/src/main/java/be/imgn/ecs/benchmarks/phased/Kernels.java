package be.imgn.ecs.benchmarks.phased;

/// The constants of the phased group's systems, shared by the hosts and the idiomatic loop.
final class Kernels {

    /// The index of `Target`'s id among a shape's component ids: `Position`, `Velocity`, `One`, `Target`.
    static final int TARGET = 3;

    /// The share of a velocity lost per second.
    static final float DRAG = 0.01f;

    /// The weight of a position in `weigh`.
    static final float HALF = 0.5f;

    /// The weight of `One` in `damp`.
    static final float NUDGE = 1.0e-6f;

    private Kernels() {}
}
