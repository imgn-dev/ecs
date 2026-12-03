package be.imgn.ecs;

/// The systems of one group, run together by [#tick(float)].
///
/// The systems of a group are the methods annotated with its group annotation, an annotation type marked
/// [GroupingAnnotation]; there is no `@System` annotation. The [package documentation][be.imgn.ecs] shows how to
/// declare one.
///
/// @since 0.1.0
public interface SystemGroup {

    /// Runs every system of the group once, in the group's order, each over all its matching entities.
    ///
    /// If a system throws, the tick stops: the following systems do not run, the throwable propagates unchanged,
    /// and the next tick runs normally. Component values a system already wrote stay written.
    ///
    /// @param delta the time step handed to the systems' [Delta] parameters
    /// @throws IllegalArgumentException if `delta` is negative, NaN or infinite
    /// @throws IllegalStateException if a tick of this engine is running, as when a system ticks a group
    /// @since 0.1.0
    void tick(float delta);
}
