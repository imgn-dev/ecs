package be.imgn.ecs.internal;

/// The engine side of an activation target: what a command buffer sets when it applies an activation operation.
interface Switch {

    /// Sets the target's systems active or inactive, with no tick check: the caller checked.
    void set(boolean active);

    /// Returns the world of the target's engine, which a buffer compares with its own.
    WorldImpl world();
}
