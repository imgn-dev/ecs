package be.imgn.ecs.spi;

import be.imgn.ecs.World;

/// What the engine hands to [SystemContribution#create(EngineContext)] for building systems.
///
/// @since 0.1.0
public interface EngineContext {

    /// Returns a component's id in this engine.
    ///
    /// @param binaryName the component type's binary name
    /// @return the component's id, or `-1` if the world has no descriptor for it (engine build then fails, naming
    ///     the
    /// component and the system)
    /// @since 0.1.0
    int componentId(String binaryName);

    /// Returns the engine's world, for the systems' `World` parameters.
    ///
    /// @return the world
    /// @since 0.1.0
    World world();
}
