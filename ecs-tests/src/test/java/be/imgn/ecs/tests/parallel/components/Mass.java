package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// The mass of a body of the sequential-equivalence scene.
@Component
public interface Mass {

    /// Returns the mass.
    ///
    /// @return the mass
    float mass();

    /// Sets the mass.
    ///
    /// @param mass the mass
    void mass(float mass);
}
