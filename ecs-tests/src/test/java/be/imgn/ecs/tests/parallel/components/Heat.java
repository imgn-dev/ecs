package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// The heat of a body: written by a `@Parallel` system, watched by `@Changed` systems.
@Component
public interface Heat {

    /// Returns the heat.
    ///
    /// @return the heat
    int heat();

    /// Sets the heat.
    ///
    /// @param heat the heat
    void heat(int heat);
}
