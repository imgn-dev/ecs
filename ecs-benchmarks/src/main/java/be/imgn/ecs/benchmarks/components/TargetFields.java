package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// Another entity's handle, in the field shape; `0L` for none.
@Component
public class TargetFields {
    /// The target's handle, or `0L`.
    public long entity;
}
