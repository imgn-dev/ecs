package be.imgn.ecs;

/// The parent-child relationship the engine ships: an entity holding `ChildOf` is a child of its [#parent].
///
/// Destroying a parent destroys its children, and theirs in turn ([OnTargetDestroyed#DESTROY_SOURCE]). The children
/// of a parent are walked through `RelationStore<ChildOf>`, a system parameter or
/// `world.relationStore(ChildOf.class)`:
///
/// ```java
/// for (long child = children.firstSource(parent); child != 0L; child = children.nextSource(child)) {
///     ...
/// }
/// ```
///
/// A child is added with a value naming its parent, never with a value-less add. Adding it again with another parent
/// re-parents the child. Every world registers `ChildOf`, which costs nothing until a child is added.
///
/// @since 0.1.0
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.DESTROY_SOURCE)
public class ChildOf {

    /// The parent's handle.
    ///
    /// @since 0.1.0
    @EntityRef
    public long parent;

    /// Creates a value without parent (`0L`); set [#parent] before adding it.
    ///
    /// @since 0.1.0
    public ChildOf() {}
}
