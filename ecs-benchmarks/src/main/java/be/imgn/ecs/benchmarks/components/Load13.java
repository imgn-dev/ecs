package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// One of the sixteen components of `ParallelScalingBenchmark`'s `independentSystems`, in the accessor shape.
@Component
public interface Load13 {

    /// Returns the value.
    ///
    /// @return the value
    float v();

    /// Sets the value.
    ///
    /// @param v the value
    void v(float v);
}
