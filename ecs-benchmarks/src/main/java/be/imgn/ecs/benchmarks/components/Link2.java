package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// The component written by chain 2 of `ParallelScalingBenchmark`'s `chains`.
@Component
public interface Link2 {

    /// Returns the value.
    ///
    /// @return the value
    float v();

    /// Sets the value.
    ///
    /// @param v the value
    void v(float v);
}
