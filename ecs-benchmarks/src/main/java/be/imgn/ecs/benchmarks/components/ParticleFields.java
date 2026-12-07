package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A particle `ParallelScalingBenchmark`'s `parallelHeavy` simulates, in the field shape.
@Component
public class ParticleFields {
    /// The state.
    public float x;

    /// Creates a component; the world creates its own.
    public ParticleFields() {}
}
