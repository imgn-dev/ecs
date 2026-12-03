package be.imgn.ecs.spi;

/// The systems of one host class, generated as `$Host$$Systems` and contributed to `Set<SystemContribution>`.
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
}
