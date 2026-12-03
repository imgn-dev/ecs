package be.imgn.ecs;

import java.lang.annotation.Annotation;

/// The engine: the world and the systems that run over it, grouped by their group annotation.
///
/// A system is a method annotated with a group annotation, an annotation type marked [GroupingAnnotation]; there is
/// no `@System` annotation. The [package documentation][be.imgn.ecs] shows how to declare one.
///
/// The engine is an inject singleton; obtain it from the injector, or inject `Provider<Engine>` into a class that
/// systems depend on.
///
/// @since 0.1.0
public interface Engine {

    /// Returns the world the systems of this engine run over.
    ///
    /// @return the world
    /// @since 0.1.0
    World world();

    /// Returns the systems of a group, which a tick runs in their defined order.
    ///
    /// Look the group up once, at setup, and keep it: the same instance is returned on every call. A key no system
    /// uses gives an empty group.
    ///
    /// @param group the group annotation, an annotation type marked [GroupingAnnotation]
    /// @return the group's systems
    /// @throws NullPointerException if `group` is `null`
    /// @since 0.1.0
    SystemGroup systems(Class<? extends Annotation> group);
}
