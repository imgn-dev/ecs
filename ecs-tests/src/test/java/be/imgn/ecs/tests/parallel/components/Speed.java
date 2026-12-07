package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// The speed of a body of the sequential-equivalence scene.
@Component
public interface Speed {

    /// Returns the speed.
    ///
    /// @return the speed
    float speed();

    /// Sets the speed.
    ///
    /// @param speed the speed
    void speed(float speed);
}
