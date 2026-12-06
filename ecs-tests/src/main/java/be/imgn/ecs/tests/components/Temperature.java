package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// The temperature of an entity: an accessor interface.
@Component
public interface Temperature {

    /// Returns the temperature in degrees Celsius.
    ///
    /// @return the temperature
    float celsius();

    /// Sets the temperature in degrees Celsius.
    ///
    /// @param celsius the temperature
    void celsius(float celsius);
}
