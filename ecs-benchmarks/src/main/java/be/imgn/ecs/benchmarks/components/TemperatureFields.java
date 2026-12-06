package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A temperature, in the field shape: what `CursorScanBenchmark` scans.
@Component
public class TemperatureFields {
    /// The temperature, in degrees Celsius.
    public float celsius;
}
