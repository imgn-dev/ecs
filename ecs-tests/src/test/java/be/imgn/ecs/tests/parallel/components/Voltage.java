package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// The voltage of a body, raised from a query's count.
@Component
public interface Voltage {

    /// Returns the voltage.
    ///
    /// @return the voltage
    int voltage();

    /// Sets the voltage.
    ///
    /// @param voltage the voltage
    void voltage(int voltage);
}
