package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Selects the entities for which any of these components changed since the system last started: a write-back or
/// a store write that changed a member's bits, or an add.
///
/// On a system method, the system runs only for those entities; on a [Query] parameter, the query holds only them,
/// for the system's window. Within one annotation, an entity passes when any listed component changed, as with
/// [WithAny]; `@Changed` and [Added] on one element both apply. The listed components are required, as if listed in
/// [With].
///
/// The window of a run is `since < stamp < start`: changes made after the system's previous start and before its
/// current one, so a system never sees its own writes, and a system that never ran sees every existing entity.
/// Changes made between ticks are seen on the next run. Tags have no value that can change: they go in [Added].
/// Provided values (see [ValueAnnotation]) are not tracked.
///
/// ```java
/// @Render
/// @Changed(Health.class)
/// void refresh(@Read Health health, HealthBar bar) {
///     bar.width = health.points * 0.5f;
/// }
/// ```
///
/// @since 0.1.0
@Retention(CLASS)
@Target({METHOD, PARAMETER})
public @interface Changed {

    /// Returns the components.
    ///
    /// @return the component types, at least one, none of them a tag
    /// @since 0.1.0
    Class<?>[] value();
}
