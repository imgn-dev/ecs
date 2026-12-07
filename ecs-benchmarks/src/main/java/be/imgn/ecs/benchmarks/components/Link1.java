package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// The component written by chain 1 of `ParallelScalingBenchmark`'s `chains`.
@Component
public interface Link1 {

    /// Returns the value.
    ///
    /// @return the value
    float v();

    /// Sets the value.
    ///
    /// @param v the value
    void v(float v);
}
