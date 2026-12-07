package be.imgn.ecs;

import java.lang.annotation.Annotation;

/// The engine: the world and the systems that run over it, grouped by their group annotation.
///
/// A system is a method annotated with a group annotation, an annotation type marked [GroupingAnnotation], with a
/// phase annotation of a group, marked [PhaseAnnotation], or with [Standalone]; there is no `@System` annotation,
/// since it would shadow `java.lang.System`. The [package documentation][be.imgn.ecs] shows the three ways to declare
/// one.
///
/// With worker threads ([EngineConfig#workers(java.util.concurrent.ThreadFactory)]), it owns them until [#close()].
///
/// The engine is an inject singleton; obtain it from the injector, or inject `Provider<Engine>` into a class that
/// systems depend on.
///
/// @since 0.1.0
public interface Engine extends AutoCloseable {

    /// Returns the world the systems of this engine run over.
    ///
    /// @return the world
    /// @since 0.1.0
    World world();

    /// Returns the systems of a group, every phase of it included, which a tick runs in their defined order.
    ///
    /// Look the group up once, at setup, and keep it: the same instance is returned on every call. A key no system
    /// uses gives an empty group.
    ///
    /// @param group the group annotation, an annotation type marked [GroupingAnnotation]
    /// @return the group's systems
    /// @throws NullPointerException if `group` is `null`
    /// @throws IllegalArgumentException if `group` is a phase, which is part of its group's tick, or [Standalone],
    /// whose systems form no group
    /// @since 0.1.0
    SystemGroup systems(Class<? extends Annotation> group);

    /// Returns the handle of a system, grouped or [Standalone].
    ///
    /// A lookup allocates the handle: look it up once and keep it. It is legal during a tick too, for a host that
    /// looks a handle up on first use.
    ///
    /// @param host the class that declares the system method, the one it was compiled in
    /// @param method the system method's name, unique in its class
    /// @param <H> the host class
    /// @return the system's handle
    /// @throws NullPointerException if an argument is `null`
    /// @throws IllegalArgumentException if `host` declares no system named `method`, or if the system's host
    /// instance is not an instance of `host`, which happens only when `host` comes from another class loader
    /// @since 0.1.0
    <H> SystemHandle<H> system(Class<H> host, String method);

    /// Tells whether the engine has a system, as for an optional feature compiled in another module.
    ///
    /// @param host the class that declares the system method
    /// @param method the system method's name
    /// @return `true` if [#system(Class, String)] finds it
    /// @throws NullPointerException if an argument is `null`
    /// @since 0.1.0
    boolean hasSystem(Class<?> host, String method);

    /// Stops and joins the worker threads; the engine's `@PreDestroy`, so closing the injector closes it. Idempotent.
    ///
    /// Afterwards, ticks of its groups and systems and the activation of systems throw [IllegalStateException],
    /// as does recording `activate` or `deactivate` into any [Commands]; the world stays usable, its observers
    /// included, and toggles recorded into [World#commands()] before it still apply when the last open
    /// cursor returns.
    ///
    /// @throws IllegalStateException if called during a tick or from an observer
    /// @since 0.1.0
    @Override
    void close();
}
