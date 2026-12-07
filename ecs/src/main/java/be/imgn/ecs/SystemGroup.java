package be.imgn.ecs;

/// The systems of one group, run together by [#tick(float)].
///
/// The systems of a group are the methods annotated with its group annotation, an annotation type marked
/// [GroupingAnnotation], or with one of its phase annotations, marked [PhaseAnnotation]; there is no `@System`
/// annotation, since it would shadow `java.lang.System`. The [package documentation][be.imgn.ecs] shows both ways to
/// declare one.
///
/// @since 0.1.0
public interface SystemGroup {

    /// Runs the systems of the group, phase by phase in its defined order, then applies the structural changes they
    /// recorded on their [Commands], in the same order. A per-entity system runs over all its matching entities, a
    /// no-entity system once; an [Interval] system runs only when its interval has accumulated.
    ///
    /// A [Flush] system applies what was recorded up to it right after it runs. If a system throws, the tick stops:
    /// the following systems do not run, the changes recorded since the last flush are discarded (their provisional
    /// handles become stale), the throwable propagates unchanged, and the next tick runs normally. Component values
    /// a system already wrote, and what an earlier flush applied, stay. A flush that throws stops the tick the same
    /// way, keeping what it applied before the failing change.
    ///
    /// @param delta the time step handed to the systems' [Delta] parameters
    /// @throws IllegalArgumentException if `delta` is negative, NaN or infinite
    /// @throws IllegalStateException if a tick of this engine is running, as when a system ticks a group, if a
    /// [Cursor] opened between ticks is open, or if applying a buffer meets a provisional handle whose own
    /// buffer is not applied yet
    /// @since 0.1.0
    void tick(float delta);
}
