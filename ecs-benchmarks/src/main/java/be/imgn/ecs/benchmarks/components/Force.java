package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// The field a particle of `parallelHeavy` is in, read only, in the accessor shape: its state becomes `x * a + b *
/// delta`, sixteen times per tick.
@Component
public interface Force {

    /// Returns the factor.
    ///
    /// @return the factor
    float a();

    /// Sets the factor.
    ///
    /// @param a the factor
    void a(float a);

    /// Returns the offset per second.
    ///
    /// @return the offset
    float b();

    /// Sets the offset per second.
    ///
    /// @param b the offset
    void b(float b);
}
