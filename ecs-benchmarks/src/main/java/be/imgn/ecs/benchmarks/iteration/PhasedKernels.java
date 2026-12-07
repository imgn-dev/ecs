package be.imgn.ecs.benchmarks.iteration;

/// The constants of the phased group's `drag` and `bound`, shared by the hosts and the idiomatic loop.
final class PhasedKernels {

    /// The share of a velocity lost per second.
    static final float DRAG = 0.01f;

    /// The bound of either coordinate.
    static final float LIMIT = 1.0e6f;

    private PhasedKernels() {}
}
