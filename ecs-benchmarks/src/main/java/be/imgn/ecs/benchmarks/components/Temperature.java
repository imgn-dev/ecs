package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A temperature, in the accessor shape: what `CursorScanBenchmark` scans.
@Component
public interface Temperature {
    /// Returns the temperature.
    ///
    /// @return the temperature, in degrees Celsius
    float celsius();

    /// Sets the temperature.
    ///
    /// @param celsius the temperature, in degrees Celsius
    void celsius(float celsius);
}
