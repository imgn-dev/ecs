package be.imgn.ecs.spi;

import java.util.List;

/// The systems and observers of one host class, generated as `$Host$$Systems` and contributed to
/// `Set<SystemContribution>`.
///
/// @since 0.1.0
public abstract class SystemContribution {

    /// Creates a contribution.
    ///
    /// @since 0.1.0
    protected SystemContribution() {}

    /// Creates the host's systems, in declaration order, sharing one host instance.
    ///
    /// The engine calls it once, when it is built.
    ///
    /// @param context the engine's component ids and world
    /// @return the host's systems
    /// @since 0.1.0
    public abstract GeneratedSystem[] create(EngineContext context);

    /// Returns the provided values its systems provide and consume, with the kind and type they were compiled against.
    ///
    /// The engine calls it before any [#create(EngineContext)], when it checks every value use against the value
    /// descriptors present: the list is made of constants, so reading it loads no generated system class.
    ///
    /// @return one use per provision and per consumed parameter, in declaration order; empty by default
    /// @since 0.1.0
    public List<ValueUse> values() {
        return List.of();
    }

    /// Creates the host's observers, in declaration order, sharing the host instance of its systems.
    ///
    /// The engine calls it once, when it is built, right after [#create(EngineContext)]. A host with observers only
    /// has a contribution whose `create` returns no system.
    ///
    /// @param context the engine's component ids and world
    /// @return the host's observers; none by default
    /// @since 0.1.0
    public GeneratedObserver[] observers(EngineContext context) {
        return new GeneratedObserver[0];
    }
}
