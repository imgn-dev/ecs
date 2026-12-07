package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// The component of the parallel zero-allocation workload.
@Component
public interface Mote {

    /// Returns the count.
    ///
    /// @return the count
    int count();

    /// Sets the count.
    ///
    /// @param count the count
    void count(int count);
}
