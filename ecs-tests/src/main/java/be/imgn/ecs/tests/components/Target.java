package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// Another entity this one targets.
@Component
public class Target {

    /// The targeted entity's handle; `0L` for none.
    public long entity;
}
