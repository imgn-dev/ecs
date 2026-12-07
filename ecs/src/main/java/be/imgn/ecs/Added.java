package be.imgn.ecs;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Selects the entities that gained any of these components since the system last started, tags included.
///
/// On a system method, the system runs only for those entities; on a [Query] parameter, the query holds only them,
/// for the system's window. Within one annotation, an entity passes when any listed component was added, as with
/// [WithAny]; `@Added` and [Changed] on one element both apply. The listed components are required, as if listed in
/// [With]. Adding a component the entity already has overwrites it: that is a change, not an addition.
///
/// The window is the one [Changed] describes.
///
/// ```java
/// @Update
/// @Added(Body.class)
/// void insert(@Read Body body, @Read Position position, @EntityId long entity) {
///     grid.insert(entity, position.x(), position.y(), body.radius);
/// }
/// ```
///
/// @since 0.1.0
@Retention(CLASS)
@Target({METHOD, PARAMETER})
public @interface Added {

    /// Returns the components.
    ///
    /// @return the component types, at least one; tags are allowed
    /// @since 0.1.0
    Class<?>[] value();
}
