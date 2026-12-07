package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A particle `ParallelScalingBenchmark`'s `parallelHeavy` simulates, in the accessor shape.
@Component
public interface Particle {

    /// Returns the state.
    ///
    /// @return the state
    float x();

    /// Sets the state.
    ///
    /// @param x the state
    void x(float x);
}
