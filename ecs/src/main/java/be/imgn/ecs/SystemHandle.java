package be.imgn.ecs;

import java.util.Optional;

/// A system, looked up with [Engine#system(Class, String)]: it activates and deactivates the system, ticks it on its
/// own, and gives the host instance its method is called on.
///
/// Look a handle up once and keep it: the lookup allocates, the handle's methods do not. Two handles of one system
/// are equal.
///
/// @param <H> the host class
/// @since 0.1.0
public sealed interface SystemHandle<H> extends Activatable permits be.imgn.ecs.internal.SystemView {

    /// Returns the host instance the system's method is called on, the one inject created.
    ///
    /// @return the host instance
    /// @since 0.1.0
    H bean();

    /// Returns the system's group.
    ///
    /// @return the group, or an empty optional for a [Standalone] system
    /// @since 0.1.0
    Optional<SystemGroup> group();

    /// Ticks the system on its own: it runs once, as in a tick of a group holding only it, then the structural
    /// changes it recorded are applied. A per-entity system runs over all its matching entities, a no-entity system
    /// once, an [Interval] system when its interval has accumulated, sharing its accumulator with its group's
    /// ticks.
    ///
    /// A grouped system's phase and ordering constraints have nothing to order here. The checks are those of
    /// [SystemGroup#tick(float)], in the same order: the delta first, then a running tick, then an open cursor;
    /// after them, an inactive system returns at once. If the system throws, the changes it recorded are discarded,
    /// the throwable propagates unchanged, and the next tick runs normally.
    ///
    /// @param delta the time step handed to the system's [Delta] parameter
    /// @throws IllegalArgumentException if `delta` is negative, NaN or infinite
    /// @throws IllegalStateException if a tick of this engine is running, as when a system ticks a handle, if an
    /// observer is running, or if a [Cursor] opened between ticks is open
    /// @since 0.1.0
    void tick(float delta);
}
