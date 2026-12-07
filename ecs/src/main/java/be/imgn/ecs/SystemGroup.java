package be.imgn.ecs;

/// The systems of one group, run together by [#tick(float)].
///
/// The systems of a group are the methods annotated with its group annotation, an annotation type marked
/// [GroupingAnnotation], or with one of its phase annotations, marked [PhaseAnnotation]; a [Standalone] system
/// belongs to no group. There is no `@System` annotation, since it would shadow `java.lang.System`. The
/// [package documentation][be.imgn.ecs] shows the three ways to declare a system.
///
/// @since 0.1.0
public interface SystemGroup {

    /// Runs the systems of the group, phase by phase in its defined order, then applies the structural changes they
    /// recorded on their [Commands], in the same order. A per-entity system runs over all its matching entities, a
    /// no-entity system once; an [Interval] system runs only when its interval has accumulated; a deactivated
    /// system is skipped (see [Activatable]).
    ///
    /// A [Flush] system applies what was recorded up to it right after it runs, even when it is deactivated. If a
    /// system throws, the tick stops: the following systems do not run, the changes recorded since the last flush
    /// are discarded (their provisional handles become stale), the throwable propagates unchanged, and the next
    /// tick runs normally. Component values a system already wrote, and what an earlier flush applied, stay.
    /// A flush that throws stops the tick the same way, keeping what it applied before the failing change.
    ///
    /// The checks come in this order: the delta, then a running tick, then an open cursor.
    ///
    /// @param delta the time step handed to the systems' [Delta] parameters
    /// @throws IllegalArgumentException if `delta` is negative, NaN or infinite
    /// @throws IllegalStateException if a tick of this engine is running, as when a system ticks a group, if an
    /// observer is running, if a [Cursor] opened between ticks is open, or if applying a buffer meets a provisional
    /// handle whose own buffer is not applied yet
    /// @since 0.1.0
    void tick(float delta);

    /// Returns the handle of a host's systems in this group, every phase of it included.
    ///
    /// A lookup allocates the handle: look it up once and keep it.
    ///
    /// @param host the class that declares the system methods
    /// @param <H> the host class
    /// @return the handle of its systems in this group
    /// @throws NullPointerException if `host` is `null`
    /// @throws IllegalArgumentException if `host` has no system in this group
    /// @since 0.1.0
    <H> HostHandle<H> host(Class<H> host);
}
