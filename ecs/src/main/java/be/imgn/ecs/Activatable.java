package be.imgn.ecs;

/// A system or a set of systems that can be deactivated: a deactivated system is skipped by every tick, its group's
/// and its own, until it is activated again. Its group's order and flush points stay as they are.
///
/// Between ticks, [#activate()] and [#deactivate()] take effect at once, also while a [Cursor] opened between ticks
/// is open, since activation is not a structural change. During any tick of the engine they throw: a system toggles
/// systems through [Commands#activate(Activatable)] and [Commands#deactivate(Activatable)], applied with its buffer.
///
/// @since 0.1.0
public sealed interface Activatable permits SystemHandle, HostHandle {

    /// Activates the systems: the next ticks run them again.
    ///
    /// @throws IllegalStateException if an observer or a tick of the engine is running
    /// @since 0.1.0
    void activate();

    /// Deactivates the systems: the next ticks skip them, and an [Interval] system's accumulator does not grow.
    ///
    /// @throws IllegalStateException if an observer or a tick of the engine is running
    /// @since 0.1.0
    void deactivate();

    /// Tells whether the systems are active.
    ///
    /// @return `true` if the system is active; for a [HostHandle], if every system of the host in the group is
    /// @since 0.1.0
    boolean isActive();
}
