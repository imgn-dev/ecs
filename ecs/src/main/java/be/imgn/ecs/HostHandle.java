package be.imgn.ecs;

/// The systems of one host in one group, every phase of it included, looked up with [SystemGroup#host(Class)]: it
/// activates and deactivates them together, and gives the host instance.
///
/// Two handles of one host in one group are equal.
///
/// @param <H> the host class
/// @since 0.1.0
public sealed interface HostHandle<H> extends Activatable permits be.imgn.ecs.internal.HostView {

    /// Returns the host instance the systems' methods are called on, the one inject created.
    ///
    /// @return the host instance
    /// @since 0.1.0
    H bean();
}
