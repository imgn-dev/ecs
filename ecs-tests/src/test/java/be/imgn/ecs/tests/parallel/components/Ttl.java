package be.imgn.ecs.tests.parallel.components;

import be.imgn.ecs.Component;

/// The ticks a body has left before a `@Parallel` system destroys it.
@Component
public interface Ttl {

    /// Returns the ttl.
    ///
    /// @return the ttl
    int ttl();

    /// Sets the ttl.
    ///
    /// @param ttl the ttl
    void ttl(int ttl);
}
