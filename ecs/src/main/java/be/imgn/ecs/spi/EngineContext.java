package be.imgn.ecs.spi;

import be.imgn.ecs.Commands;
import be.imgn.ecs.World;

/// What the engine hands to [SystemContribution#create(EngineContext)] for building systems.
///
/// @since 0.1.0
public interface EngineContext {

    /// Returns a component's id in this engine.
    ///
    /// @param binaryName the component type's binary name
    /// @return the component's id, or `-1` if the world has no descriptor for it (engine build then fails, naming
    /// the component and the system)
    /// @since 0.1.0
    int componentId(String binaryName);

    /// Returns the engine's world, for the systems' `World` parameters.
    ///
    /// @return the world
    /// @since 0.1.0
    World world();

    /// Returns the world's store support, for the systems' `Store` parameters.
    ///
    /// @return the store support
    /// @since 0.1.0
    StoreSupport stores();

    /// Returns the id of the component of a member's `Store` parameter, for the store's constructor.
    ///
    /// @param member the member's metadata, the one its generated system reports
    /// @param binaryName the component type's binary name
    /// @return the component's id
    /// @throws NullPointerException if an argument is `null`
    /// @throws IllegalStateException if the world has no descriptor for the component (naming the component and the
    /// member)
    /// @since 0.1.0
    int storeComponentId(MemberInfo member, String binaryName);

    /// Returns a member's buffer, for its `Commands` parameter and as the owner of its `Store` parameters.
    ///
    /// The first call for a member creates its buffer; later calls return the same one. A system's buffer is
    /// applied at the end of its group's tick, in the group's system order, or earlier by a `@Flush` system.
    ///
    /// @param member the member's metadata, the one its generated system reports
    /// @return the member's buffer
    /// @throws NullPointerException if `member` is `null`
    /// @throws IllegalStateException if the engine is already built
    /// @since 0.1.0
    Commands commands(MemberInfo member);
}
