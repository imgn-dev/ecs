package be.imgn.ecs;

/// What happens to the sources of a [Relation] when their target is destroyed, or when the relationship is added with
/// a target that is dead at its flush.
///
/// Whatever the policy, the target's list of sources is unlinked. Every removal and destruction a policy causes
/// belongs to the round of the destruction, and raises its observer events.
///
/// @since 0.1.0
public enum OnTargetDestroyed {

    /// The relationship is removed from each source; an add with a dead target is dropped, and removes the
    /// relationship the source had.
    ///
    /// @since 0.1.0
    REMOVE,

    /// Each source is destroyed, cascading to its own sources; an add with a dead target destroys the source.
    ///
    /// @since 0.1.0
    DESTROY_SOURCE,

    /// Each source keeps its stale value, unlinked; an add with a dead target stores the value unlinked.
    ///
    /// @since 0.1.0
    NONE
}
