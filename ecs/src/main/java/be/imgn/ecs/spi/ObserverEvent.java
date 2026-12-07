package be.imgn.ecs.spi;

/// The event an observer reacts to.
///
/// @since 0.1.0
public enum ObserverEvent {
    /// A component added to an entity that did not hold it: `@OnAdd`.
    ///
    /// @since 0.1.0
    ADD,
    /// A component removed from an entity, by a removal or by the entity's destruction: `@OnRemove`.
    ///
    /// @since 0.1.0
    REMOVE,
    /// An entity created: `@OnCreate`.
    ///
    /// @since 0.1.0
    CREATE,
    /// An entity destroyed: `@OnDestroy`.
    ///
    /// @since 0.1.0
    DESTROY
}
